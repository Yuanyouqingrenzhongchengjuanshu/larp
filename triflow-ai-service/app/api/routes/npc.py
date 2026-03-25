from fastapi import APIRouter, Depends

from app.api.deps import get_container, require_internal_service_token
from app.core.dependencies import ServiceContainer
from app.schemas.npc import NpcRespondRequest, NpcRespondResponse

router = APIRouter(
    prefix="/internal/ai",
    tags=["internal-ai"],
    dependencies=[Depends(require_internal_service_token)],
)


@router.post("/npc/respond", response_model=NpcRespondResponse)
def npc_respond(
    request: NpcRespondRequest,
    container: ServiceContainer = Depends(get_container),
) -> NpcRespondResponse:
    return container.npc_interaction_service.respond(request)
