import argparse
from dataclasses import dataclass, field
from datetime import datetime, timezone
import json
import math
from pathlib import Path
import sys
import time
from typing import Any, Callable
from urllib import request

AI_SERVICE_ROOT = Path(__file__).resolve().parents[1]
if str(AI_SERVICE_ROOT) not in sys.path:
    sys.path.insert(0, str(AI_SERVICE_ROOT))

from app.core.config import Settings


REPO_ROOT = Path(__file__).resolve().parents[2]
DEFAULT_OUTPUT = REPO_ROOT / "output" / "local-demo-latency-result.json"


@dataclass(frozen=True)
class EndpointSpec:
    name: str
    method: str
    url: str
    payload: dict[str, Any] | None = None
    headers: dict[str, str] = field(default_factory=dict)


def run_measurement(
    endpoints: list[EndpointSpec] | None = None,
    samples: int = 3,
    output_path: Path | None = None,
    request_fn: Callable[[EndpointSpec], int] | None = None,
    timer_fn: Callable[[], float] | None = None,
) -> dict[str, Any]:
    endpoints = endpoints or _default_endpoints()
    request_fn = request_fn or _send_request
    timer_fn = timer_fn or time.perf_counter
    summaries = [
        _measure_endpoint(endpoint, samples=samples, request_fn=request_fn, timer_fn=timer_fn)
        for endpoint in endpoints
    ]
    total_successes = sum(item["successCount"] for item in summaries)
    total_samples = sum(item["sampleCount"] for item in summaries)
    result = {
        "status": "PASS" if total_samples and total_successes == total_samples else "FAIL",
        "generatedAt": datetime.now(timezone.utc).isoformat(),
        "sampleCount": total_samples,
        "overallSuccessRate": round(total_successes / total_samples, 4) if total_samples else 0.0,
        "endpoints": summaries,
    }
    target = output_path or DEFAULT_OUTPUT
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(json.dumps(result, ensure_ascii=False, indent=2), encoding="utf-8")
    return result


def _default_endpoints() -> list[EndpointSpec]:
    settings = Settings.from_env()
    return [
        EndpointSpec(
            name="ai_consistency_check",
            method="POST",
            url="http://127.0.0.1:8001/internal/ai/consistency/check",
            headers={
                "Content-Type": "application/json",
                "X-Internal-Service-Token": settings.internal_service_token,
            },
            payload={
                "sessionId": "session_local_latency",
                "candidateReply": "我只按已公开线索回答，不提前揭示隐藏真相。",
                "hardState": {
                    "sessionStatus": "PLAYING",
                    "currentStageId": "stage-investigation",
                },
                "visibleClues": [{"clueId": "clue-ledger-page-seven", "name": "账册第七页撕痕"}],
                "branchState": {"currentBranchId": "branch-investigation-confrontation"},
                "checkMode": "PRE_RETURN",
            },
        ),
        EndpointSpec(name="server_doc", method="GET", url="http://127.0.0.1:7100/doc.html"),
        EndpointSpec(name="web_home", method="GET", url="http://127.0.0.1:7200"),
    ]


def _measure_endpoint(
    endpoint: EndpointSpec,
    samples: int,
    request_fn: Callable[[EndpointSpec], int],
    timer_fn: Callable[[], float],
) -> dict[str, Any]:
    durations: list[float] = []
    statuses: list[int | str] = []
    for _ in range(samples):
        start = timer_fn()
        try:
            status = request_fn(endpoint)
        except Exception as exc:  # noqa: BLE001 - report local demo failures without hiding endpoint identity.
            status = exc.__class__.__name__
        elapsed_ms = max((timer_fn() - start) * 1000, 0.0)
        durations.append(elapsed_ms)
        statuses.append(status)

    success_count = sum(1 for status in statuses if isinstance(status, int) and 200 <= status < 400)
    return {
        "name": endpoint.name,
        "method": endpoint.method,
        "url": endpoint.url,
        "sampleCount": samples,
        "successCount": success_count,
        "successRate": round(success_count / samples, 4) if samples else 0.0,
        "p50Ms": _percentile(durations, 0.50),
        "p95Ms": _percentile(durations, 0.95),
        "avgMs": round(sum(durations) / len(durations), 2) if durations else 0.0,
        "minMs": round(min(durations), 2) if durations else 0.0,
        "maxMs": round(max(durations), 2) if durations else 0.0,
        "statuses": statuses,
    }


def _send_request(endpoint: EndpointSpec) -> int:
    body = None
    if endpoint.payload is not None:
        body = json.dumps(endpoint.payload, ensure_ascii=False).encode("utf-8")
    req = request.Request(
        endpoint.url,
        data=body,
        headers=endpoint.headers,
        method=endpoint.method,
    )
    with request.urlopen(req, timeout=10) as response:
        response.read()
        return int(response.status)


def _percentile(values: list[float], percentile: float) -> float:
    if not values:
        return 0.0
    ordered = sorted(values)
    index = min(math.ceil(percentile * len(ordered)) - 1, len(ordered) - 1)
    return round(ordered[max(index, 0)], 2)


def _parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Measure local Triflow demo endpoint latency.")
    parser.add_argument("--samples", type=int, default=3, help="Samples per endpoint.")
    parser.add_argument("--output", type=Path, default=DEFAULT_OUTPUT, help="Output JSON path.")
    return parser.parse_args()


if __name__ == "__main__":
    args = _parse_args()
    report = run_measurement(samples=args.samples, output_path=args.output)
    print(json.dumps(report, ensure_ascii=False, indent=2))
