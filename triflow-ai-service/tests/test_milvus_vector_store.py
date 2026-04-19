import json
import unittest

from app.core.config import Settings
from app.retrieval.in_memory_vector_store import InMemoryVectorStore
from app.retrieval.milvus_vector_store import MilvusVectorStore
from app.retrieval.vector_store_factory import create_vector_store


class StubEmbeddingFunction:

    def encode_documents(self, texts: list[str]) -> list[list[float]]:
        return [self._encode(text) for text in texts]

    def encode_queries(self, texts: list[str]) -> list[list[float]]:
        return [self._encode(text) for text in texts]

    @staticmethod
    def _encode(text: str) -> list[float]:
        return [float(len(text)), float(text.count("旧契")), 1.0]


class FakeSchema:

    def __init__(self) -> None:
        self.fields: list[tuple[str, object, dict[str, object]]] = []

    def add_field(self, name: str, data_type: object, **kwargs: object) -> None:
        self.fields.append((name, data_type, kwargs))


class FakeIndexParams:

    def __init__(self) -> None:
        self.indexes: list[dict[str, object]] = []

    def add_index(self, **kwargs: object) -> None:
        self.indexes.append(kwargs)


class FakeMilvusClient:

    def __init__(self) -> None:
        self.collections: dict[str, list[dict[str, object]]] = {}
        self.created: dict[str, dict[str, object]] = {}
        self.destructive_calls: list[str] = []

    def has_collection(self, collection_name: str) -> bool:
        return collection_name in self.collections

    def create_schema(self, **kwargs: object) -> FakeSchema:
        schema = FakeSchema()
        schema.options = kwargs
        return schema

    def prepare_index_params(self) -> FakeIndexParams:
        return FakeIndexParams()

    def create_collection(
        self,
        collection_name: str,
        schema: FakeSchema,
        index_params: FakeIndexParams,
    ) -> None:
        self.collections[collection_name] = []
        self.created[collection_name] = {
            "schema": schema,
            "index_params": index_params,
        }

    def load_collection(self, collection_name: str) -> None:
        self.created[collection_name]["loaded"] = True

    def upsert(self, collection_name: str, data: list[dict[str, object]]) -> None:
        self.collections[collection_name].extend(data)

    def search(
        self,
        collection_name: str,
        data: list[list[float]],
        anns_field: str,
        limit: int,
        output_fields: list[str],
        filter: str | None = None,
        search_params: dict[str, object] | None = None,
    ) -> list[list[dict[str, object]]]:
        del data, anns_field, output_fields, search_params
        rows = self.collections.get(collection_name, [])
        if filter:
            rows = [
                row for row in rows
                if all(f'{key} == "{value}"' in filter for key, value in {"sessionId": row.get("sessionId")}.items() if value)
            ]
        hits = [
            {
                "id": row["id"],
                "distance": 0.91,
                "entity": {
                    "id": row["id"],
                    "text": row["text"],
                    "metadata_json": row["metadata_json"],
                },
            }
            for row in rows[:limit]
        ]
        return [hits]

    def drop_collection(self, collection_name: str) -> None:
        self.destructive_calls.append(f"drop:{collection_name}")

    def delete(self, collection_name: str, **kwargs: object) -> None:
        del kwargs
        self.destructive_calls.append(f"delete:{collection_name}")


class MilvusVectorStoreTest(unittest.TestCase):

    def test_factory_should_use_in_memory_vector_store_by_default(self) -> None:
        store = create_vector_store(self._settings(vector_store_provider="memory"))

        self.assertIsInstance(store, InMemoryVectorStore)

    def test_factory_should_require_milvus_uri_when_provider_is_milvus(self) -> None:
        with self.assertRaisesRegex(ValueError, "TRIFLOW_MILVUS_URI"):
            create_vector_store(self._settings(vector_store_provider="milvus", milvus_uri=""))

    def test_milvus_store_should_upsert_and_search_with_metadata_filters(self) -> None:
        client = FakeMilvusClient()
        store = MilvusVectorStore(
            client=client,
            embedding_function=StubEmbeddingFunction(),
            text_max_length=1024,
        )

        vector_id = store.upsert(
            collection_name="plot_memory",
            text="旧契残页与三更口供形成闭环。",
            metadata={
                "sessionId": "session_8007",
                "memoryType": "PLOT_SUMMARY",
                "tags": ["stage:confrontation"],
            },
        )
        results = store.search(
            collection_name="plot_memory",
            query="旧契口供",
            filters={"sessionId": "session_8007"},
        )

        self.assertTrue(vector_id.startswith("vec_"))
        self.assertIn("plot_memory", client.created)
        self.assertEqual([], client.destructive_calls)
        self.assertEqual(1, len(client.collections["plot_memory"]))
        stored = client.collections["plot_memory"][0]
        self.assertEqual("session_8007", stored["sessionId"])
        self.assertEqual("PLOT_SUMMARY", stored["memoryType"])
        self.assertEqual(
            ["stage:confrontation"],
            json.loads(str(stored["metadata_json"]))["tags"],
        )
        self.assertEqual(1, len(results))
        self.assertEqual("plot_memory", results[0].source)
        self.assertEqual("旧契残页与三更口供形成闭环。", results[0].snippet)
        self.assertEqual("session_8007", results[0].metadata["sessionId"])

    def test_milvus_store_should_not_allow_metadata_to_override_reserved_fields(self) -> None:
        client = FakeMilvusClient()
        store = MilvusVectorStore(
            client=client,
            embedding_function=StubEmbeddingFunction(),
            text_max_length=1024,
        )

        vector_id = store.upsert(
            collection_name="plot_memory",
            text="真实记忆文本",
            metadata={
                "id": "attacker-id",
                "text": "伪造文本",
                "embedding": [0.0, 0.0, 0.0],
                "metadata_json": "{}",
                "sessionId": "session_8007",
            },
        )

        stored = client.collections["plot_memory"][0]
        self.assertEqual(vector_id, stored["id"])
        self.assertEqual("真实记忆文本", stored["text"])
        self.assertEqual(StubEmbeddingFunction._encode("真实记忆文本"), stored["embedding"])
        self.assertEqual("session_8007", json.loads(str(stored["metadata_json"]))["sessionId"])

    def _settings(
        self,
        vector_store_provider: str,
        milvus_uri: str = "",
    ) -> Settings:
        return Settings(
            service_name="Triflow AI Service",
            api_prefix="/internal/ai",
            internal_service_token="dev-internal-token",
            default_model_provider="qwen",
            memory_recent_limit=5,
            openai_base_url="",
            openai_api_key="",
            qwen_model="qwen-turbo",
            llama_model="llama-3.1-8b-instruct",
            openai_timeout_seconds=30.0,
            openai_temperature=0.2,
            vector_store_provider=vector_store_provider,
            milvus_uri=milvus_uri,
            milvus_token="",
            milvus_db_name="default",
            milvus_embedding_model="all-MiniLM-L6-v2",
            milvus_text_max_length=8192,
        )


if __name__ == "__main__":
    unittest.main()
