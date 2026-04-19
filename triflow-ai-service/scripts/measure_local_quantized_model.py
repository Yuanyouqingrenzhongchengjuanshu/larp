import argparse
from dataclasses import dataclass
from datetime import datetime, timezone
import json
import math
import os
from pathlib import Path
import re
import time
from typing import Any, Callable
from urllib import error, request


REPO_ROOT = Path(__file__).resolve().parents[2]
DEFAULT_OUTPUT = REPO_ROOT / "output" / "local-quantized-model-result.json"


@dataclass(frozen=True)
class LocalModelExperimentConfig:
    base_url: str
    api_key: str
    model: str
    quantization: str
    samples: int
    output_path: Path
    timeout_seconds: float = 60.0
    temperature: float = 0.2


@dataclass(frozen=True)
class QuantizedModelTask:
    name: str
    description: str
    prompt: str
    required_fields: tuple[str, ...]


ChatFn = Callable[[QuantizedModelTask, LocalModelExperimentConfig], tuple[int, str]]
TimerFn = Callable[[], float]


def run_experiment(
    config: LocalModelExperimentConfig,
    chat_fn: ChatFn | None = None,
    timer_fn: TimerFn | None = None,
    tasks: list[QuantizedModelTask] | None = None,
) -> dict[str, Any]:
    chat_fn = chat_fn or send_openai_compatible_chat
    timer_fn = timer_fn or time.perf_counter
    tasks = tasks or default_tasks()

    task_reports: list[dict[str, Any]] = []
    durations: list[float] = []
    unavailable_errors: list[str] = []

    for task in tasks:
      task_samples: list[dict[str, Any]] = []
      for _ in range(max(config.samples, 0)):
          start = timer_fn()
          try:
              status_code, content = chat_fn(task, config)
              elapsed_ms = max((timer_fn() - start) * 1000, 0.0)
              durations.append(elapsed_ms)
              parsed, json_error = parse_json_content(content)
              json_valid = (
                  isinstance(parsed, dict)
                  and all(field in parsed for field in task.required_fields)
              )
              validation_issues = validate_payload_schema(task, parsed) if json_valid else ["invalid_json_or_missing_fields"]
              schema_valid = not validation_issues
              task_samples.append(
                  {
                      "httpStatus": status_code,
                      "ok": 200 <= status_code < 300,
                      "durationMs": round(elapsed_ms, 2),
                      "jsonValid": json_valid,
                      "schemaValid": schema_valid,
                      "validationIssues": validation_issues,
                      "jsonError": json_error,
                      "responsePreview": preview_text(content),
                      "parsedKeys": sorted(parsed.keys()) if isinstance(parsed, dict) else [],
                  }
              )
          except Exception as exc:  # noqa: BLE001 - local endpoint probing must return a report, not crash.
              elapsed_ms = max((timer_fn() - start) * 1000, 0.0)
              message = str(exc) or exc.__class__.__name__
              if is_endpoint_unavailable(exc):
                  unavailable_errors.append(message)
              task_samples.append(
                  {
                      "httpStatus": None,
                      "ok": False,
                      "durationMs": round(elapsed_ms, 2),
                      "jsonValid": False,
                      "schemaValid": False,
                      "validationIssues": ["request_failed"],
                      "jsonError": exc.__class__.__name__,
                      "error": message,
                      "responsePreview": "",
                      "parsedKeys": [],
                  }
              )
      task_reports.append(
          {
              "name": task.name,
              "description": task.description,
              "requiredFields": list(task.required_fields),
              "samples": task_samples,
          }
      )

    flat_samples = [sample for task in task_reports for sample in task["samples"]]
    total_samples = len(flat_samples)
    success_count = sum(1 for sample in flat_samples if sample["ok"])
    json_parse_success_count = sum(1 for sample in flat_samples if sample["jsonValid"])
    schema_validation_success_count = sum(1 for sample in flat_samples if sample["schemaValid"])
    skip_reason = None
    if total_samples and success_count == 0 and unavailable_errors:
        status = "SKIPPED"
        skip_reason = "local_model_endpoint_unavailable"
    elif total_samples and success_count == total_samples and schema_validation_success_count == total_samples:
        status = "PASS"
    else:
        status = "FAIL"

    result = {
        "status": status,
        "skipReason": skip_reason,
        "generatedAt": datetime.now(timezone.utc).isoformat(),
        "provider": "openai-compatible-local",
        "baseUrl": config.base_url.rstrip("/"),
        "model": config.model,
        "quantization": config.quantization,
        "sampleCount": total_samples,
        "successCount": success_count,
        "jsonParseSuccessCount": json_parse_success_count,
        "schemaValidationSuccessCount": schema_validation_success_count,
        "latency": summarize_durations_ms(durations),
        "tasks": task_reports,
        "notes": [
            "该脚本直接探测本地 OpenAI-compatible 模型接口，不修改主演示链路配置。",
            "SKIPPED 表示本地模型服务未启动或不可达，不代表项目主链路失败。",
        ],
    }
    config.output_path.parent.mkdir(parents=True, exist_ok=True)
    config.output_path.write_text(
        json.dumps(result, ensure_ascii=False, indent=2),
        encoding="utf-8",
    )
    return result


def default_tasks() -> list[QuantizedModelTask]:
    return [
        QuantizedModelTask(
            name="creator_plot_json",
            description="创作者剧情节点 JSON 生成",
            required_fields=("nodes", "branches"),
            prompt=(
                "你是国风剧本杀创作助手。只输出 JSON，不要 Markdown。\n"
                "请围绕《灯影旧契》生成一个调查节点和一条分支。\n"
                "JSON 字段必须包含 nodes 和 branches。\n"
                "nodes 每项包含 summary、nodeType；branches 每项包含 triggerRule。"
            ),
        ),
        QuantizedModelTask(
            name="npc_reply_json",
            description="NPC 回复 JSON 生成",
            required_fields=(
                "reply_text",
                "scene_action",
                "memory_candidates",
                "risk_flag",
                "confidence_level",
            ),
            prompt=(
                "你扮演《灯影旧契》中的更夫阿戚。只输出 JSON，不要 Markdown。\n"
                "玩家追问：三更时谁最后离开旧当铺，灯牌为什么会错置？\n"
                "必须保守回答，不提前说出凶手。\n"
                "JSON 字段必须包含 reply_text、scene_action、memory_candidates、risk_flag、confidence_level。"
            ),
        ),
    ]


def send_openai_compatible_chat(
    task: QuantizedModelTask,
    config: LocalModelExperimentConfig,
) -> tuple[int, str]:
    payload = {
        "model": config.model,
        "temperature": config.temperature,
        "messages": [
            {
                "role": "system",
                "content": "你是沉浸式国风剧本杀平台的本地量化模型实验对象，必须优先输出合法 JSON。",
            },
            {
                "role": "user",
                "content": task.prompt,
            },
        ],
    }
    body = json.dumps(payload, ensure_ascii=False).encode("utf-8")
    endpoint = f"{config.base_url.rstrip('/')}/chat/completions"
    req = request.Request(
        endpoint,
        data=body,
        method="POST",
        headers={
            "Content-Type": "application/json",
            "Authorization": f"Bearer {config.api_key}",
        },
    )
    try:
        with request.urlopen(req, timeout=config.timeout_seconds) as response:
            raw = response.read().decode("utf-8")
            return int(response.status), extract_openai_message_content(raw)
    except error.HTTPError as exc:
        raw = exc.read().decode("utf-8", errors="ignore")
        return int(exc.code), raw


def extract_openai_message_content(raw: str) -> str:
    payload = json.loads(raw)
    choices = payload.get("choices", [])
    if not choices:
        return raw
    message = choices[0].get("message", {})
    content = message.get("content", "")
    return content if isinstance(content, str) else raw


def parse_json_content(content: str) -> tuple[Any, str | None]:
    normalized = normalize_json_text(content)
    try:
        return json.loads(normalized), None
    except json.JSONDecodeError as exc:
        return None, f"{exc.__class__.__name__}: {exc.msg}"


def validate_payload_schema(task: QuantizedModelTask, parsed: Any) -> list[str]:
    if not isinstance(parsed, dict):
        return ["payload_object"]
    if task.name == "creator_plot_json":
        issues: list[str] = []
        if not isinstance(parsed.get("nodes"), list):
            issues.append("nodes_array")
        if not isinstance(parsed.get("branches"), list):
            issues.append("branches_array")
        return issues
    if task.name == "npc_reply_json":
        issues = []
        if not isinstance(parsed.get("reply_text"), str) or not parsed.get("reply_text", "").strip():
            issues.append("reply_text_non_empty_string")
        if not isinstance(parsed.get("scene_action"), dict):
            issues.append("scene_action_object")
        if not isinstance(parsed.get("memory_candidates"), list):
            issues.append("memory_candidates_array")
        if not isinstance(parsed.get("risk_flag"), str) or not parsed.get("risk_flag", "").strip():
            issues.append("risk_flag_string")
        if not isinstance(parsed.get("confidence_level"), str) or not parsed.get("confidence_level", "").strip():
            issues.append("confidence_level_string")
        return issues
    return []


def normalize_json_text(content: str) -> str:
    normalized = re.sub(r"<think>.*?</think>", "", content or "", flags=re.DOTALL | re.IGNORECASE).strip()
    fenced = re.search(r"```json\s*(.*?)\s*```", normalized, flags=re.DOTALL | re.IGNORECASE)
    if fenced:
        normalized = fenced.group(1).strip()
    normalized = re.sub(r",(\s*[}\]])", r"\1", normalized)
    return normalized.strip()


def summarize_durations_ms(values: list[float]) -> dict[str, float | int | None]:
    ordered = sorted(values)
    if not ordered:
        return {
            "count": 0,
            "minMs": None,
            "maxMs": None,
            "avgMs": None,
            "p50Ms": None,
            "p95Ms": None,
        }
    return {
        "count": len(ordered),
        "minMs": round(ordered[0], 2),
        "maxMs": round(ordered[-1], 2),
        "avgMs": round(sum(ordered) / len(ordered), 2),
        "p50Ms": percentile(ordered, 0.50),
        "p95Ms": percentile(ordered, 0.95),
    }


def percentile(ordered_values: list[float], value: float) -> float:
    if not ordered_values:
        return 0.0
    index = min(math.ceil(value * len(ordered_values)) - 1, len(ordered_values) - 1)
    return round(ordered_values[max(index, 0)], 2)


def is_endpoint_unavailable(exc: Exception) -> bool:
    if isinstance(exc, (ConnectionError, TimeoutError, OSError)):
        return True
    message = str(exc).lower()
    return any(marker in message for marker in ("connection refused", "actively refused", "timed out", "unreachable"))


def preview_text(content: str, limit: int = 240) -> str:
    normalized = " ".join((content or "").split())
    return normalized[:limit]


def build_config_from_args(args: argparse.Namespace) -> LocalModelExperimentConfig:
    return LocalModelExperimentConfig(
        base_url=args.base_url or os.getenv("TRIFLOW_LOCAL_MODEL_BASE_URL", "http://127.0.0.1:11434/v1"),
        api_key=args.api_key or os.getenv("TRIFLOW_LOCAL_MODEL_API_KEY", "ollama"),
        model=args.model or os.getenv("TRIFLOW_LOCAL_MODEL_NAME", "qwen2.5:7b"),
        quantization=args.quantization or os.getenv("TRIFLOW_LOCAL_MODEL_QUANTIZATION", "unknown"),
        samples=args.samples,
        output_path=args.output,
        timeout_seconds=args.timeout_seconds,
        temperature=args.temperature,
    )


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Measure a local OpenAI-compatible quantized model for thesis evidence.")
    parser.add_argument("--base-url", default=None, help="OpenAI-compatible base URL, e.g. http://127.0.0.1:11434/v1")
    parser.add_argument("--api-key", default=None, help="API key placeholder for local OpenAI-compatible servers.")
    parser.add_argument("--model", default=None, help="Local model name, e.g. qwen2.5:7b")
    parser.add_argument("--quantization", default=None, help="Quantization tag, e.g. Q4_K_M or Ollama default.")
    parser.add_argument("--samples", type=int, default=1, help="Samples per task.")
    parser.add_argument("--timeout-seconds", type=float, default=60.0, help="Request timeout.")
    parser.add_argument("--temperature", type=float, default=0.2, help="Model temperature.")
    parser.add_argument("--output", type=Path, default=DEFAULT_OUTPUT, help="Output JSON path.")
    return parser.parse_args()


if __name__ == "__main__":
    experiment = run_experiment(config=build_config_from_args(parse_args()))
    print(json.dumps(experiment, ensure_ascii=False, indent=2))
