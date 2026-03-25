from fastapi import APIRouter, Depends

from app.api.deps import get_container, require_internal_service_token
from app.core.dependencies import ServiceContainer
from app.schemas.consistency import ConsistencyCheckRequest, ConsistencyCheckResponse

router = APIRouter(
    prefix="/internal/ai",
    tags=["internal-ai"],
    dependencies=[Depends(require_internal_service_token)],
)


@router.post("/consistency/check", response_model=ConsistencyCheckResponse)
def check_consistency(
    request: ConsistencyCheckRequest,
    container: ServiceContainer = Depends(get_container),
) -> ConsistencyCheckResponse:
    return container.consistency_service.check(request)
