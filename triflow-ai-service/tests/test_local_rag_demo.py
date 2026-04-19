import json
from pathlib import Path
import tempfile
import unittest

from scripts.run_local_rag_demo import run_demo


class LocalRagDemoTest(unittest.TestCase):

    def test_run_demo_should_write_local_rag_evidence_json(self) -> None:
        with tempfile.TemporaryDirectory() as temp_dir:
            output_path = Path(temp_dir) / "local-rag-demo-result.json"

            result = run_demo(output_path=output_path)

            self.assertTrue(output_path.exists())
            saved = json.loads(output_path.read_text(encoding="utf-8"))
            self.assertEqual(result, saved)
            self.assertEqual("memory", saved["vectorStoreProvider"])
            self.assertEqual("PASS", saved["status"])
            self.assertTrue(saved["checks"]["creatorKnowledgeRetrieved"])
            self.assertTrue(saved["checks"]["plotMemoryRetrieved"])
            self.assertTrue(saved["checks"]["hotMemoryRetrieved"])
            self.assertEqual(
                ["guofeng_knowledge"],
                saved["creatorEvidenceSources"],
            )
            self.assertIn("plot_memory", saved["npcEvidenceSources"])
            self.assertIn("redis_hot_memory", saved["npcEvidenceSources"])


if __name__ == "__main__":
    unittest.main()
