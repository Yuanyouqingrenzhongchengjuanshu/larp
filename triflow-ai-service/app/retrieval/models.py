from dataclasses import dataclass, field
from typing import Any


@dataclass(frozen=True)
class RetrievedEvidence:
    reference_id: str
    source: str
    snippet: str
    score: float
    metadata: dict[str, Any] = field(default_factory=dict)
