from fastapi import APIRouter

from app.api.routes.consistency import router as consistency_router
from app.api.routes.creator_assist import router as creator_assist_router
from app.api.routes.memory import router as memory_router
from app.api.routes.npc import router as npc_router

api_router = APIRouter()
api_router.include_router(creator_assist_router)
api_router.include_router(npc_router)
api_router.include_router(memory_router)
api_router.include_router(consistency_router)
