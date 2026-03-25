from fastapi import Depends, Header, HTTPException, status

from app.core.config import Settings, get_settings
from app.core.dependencies import ServiceContainer, get_service_container


def require_internal_service_token(
    x_internal_service_token: str | None = Header(default=None, alias="X-Internal-Service-Token"),
    settings: Settings = Depends(get_settings),
) -> None:
    if x_internal_service_token != settings.internal_service_token:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Invalid internal service token.",
        )


def get_container() -> ServiceContainer:
    return get_service_container()
