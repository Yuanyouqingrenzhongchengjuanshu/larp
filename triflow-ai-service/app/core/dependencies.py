from dataclasses import dataclass
from functools import lru_cache

from app.adapters.registry import ModelAdapterRegistry
from app.core.config import Settings, get_settings
from app.memory.redis_memory_store import RedisMemoryStore
from app.retrieval.retrieval_service import RetrievalService
from app.retrieval.vector_store_factory import create_vector_store
from app.services.consistency_service import ConsistencyService
from app.services.creator_assist_service import CreatorAssistService
from app.services.creator_tool_orchestrator import CreatorToolOrchestrator
from app.services.memory_service import MemoryService
from app.services.npc_service import NpcInteractionService
from app.services.npc_tool_orchestrator import NpcToolOrchestrator


@dataclass(frozen=True)
class ServiceContainer:
    creator_assist_service: CreatorAssistService
    npc_interaction_service: NpcInteractionService
    memory_service: MemoryService
    consistency_service: ConsistencyService


@lru_cache(maxsize=1)
def get_service_container() -> ServiceContainer:
    settings: Settings = get_settings()
    vector_store = create_vector_store(settings)
    memory_store = RedisMemoryStore()
    retrieval_service = RetrievalService(
        vector_store=vector_store,
        memory_store=memory_store,
        recent_limit=settings.memory_recent_limit,
    )
    consistency_service = ConsistencyService()
    model_registry = ModelAdapterRegistry(
        default_provider=settings.default_model_provider,
        settings=settings,
    )
    creator_assist_service = CreatorAssistService(
        model_registry=model_registry,
        retrieval_service=retrieval_service,
        tool_orchestrator=CreatorToolOrchestrator(),
    )
    memory_service = MemoryService(
        memory_store=memory_store,
        vector_store=vector_store,
    )
    npc_interaction_service = NpcInteractionService(
        model_registry=model_registry,
        retrieval_service=retrieval_service,
        memory_service=memory_service,
        consistency_service=consistency_service,
        tool_orchestrator=NpcToolOrchestrator(),
    )
    return ServiceContainer(
        creator_assist_service=creator_assist_service,
        npc_interaction_service=npc_interaction_service,
        memory_service=memory_service,
        consistency_service=consistency_service,
    )
