from fastapi import APIRouter, Depends

from app.api.deps import get_container, require_internal_service_token
from app.core.dependencies import ServiceContainer
from app.schemas.creator_assist import CreatorAssistRequest, CreatorAssistResponse

router = APIRouter(
    prefix="/internal/ai",
    tags=["internal-ai"],
    dependencies=[Depends(require_internal_service_token)],
)


@router.post("/creator-assist", response_model=CreatorAssistResponse)
def creator_assist(
    request: CreatorAssistRequest,
    container: ServiceContainer = Depends(get_container),
) -> CreatorAssistResponse:
    return container.creator_assist_service.assist(request)
