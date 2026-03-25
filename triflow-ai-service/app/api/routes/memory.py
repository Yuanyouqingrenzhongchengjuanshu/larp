from fastapi import APIRouter, Depends

from app.api.deps import get_container, require_internal_service_token
from app.core.dependencies import ServiceContainer
from app.schemas.memory import MemoryUpsertRequest, MemoryUpsertResponse

router = APIRouter(
    prefix="/internal/ai",
    tags=["internal-ai"],
    dependencies=[Depends(require_internal_service_token)],
)


@router.post("/memory/upsert", response_model=MemoryUpsertResponse)
def upsert_memory(
    request: MemoryUpsertRequest,
    container: ServiceContainer = Depends(get_container),
) -> MemoryUpsertResponse:
    return container.memory_service.upsert(request)
