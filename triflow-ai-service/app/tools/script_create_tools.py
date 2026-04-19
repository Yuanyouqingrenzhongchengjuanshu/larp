from __future__ import annotations

from typing import Any

from app.schemas.creator_assist import CreatorAssistRequest
from app.tools.creator_tool_types import CreatorToolContext


def _model_dump(model: CreatorAssistRequest) -> dict[str, Any]:
    if hasattr(model, "model_dump"):
        return model.model_dump()
    return model.dict()


def _clone_request(request: CreatorAssistRequest, **updates: Any) -> CreatorAssistRequest:
    payload = _model_dump(request)
    payload.update(updates)
    return CreatorAssistRequest(**payload)


def _stringify(value: Any) -> str:
    return str(value).strip() if value is not None else ""


def _parse_positive_int(value: Any) -> int | None:
    if value in (None, ""):
        return None
    try:
        parsed = int(value)
    except (TypeError, ValueError):
        return None
    return parsed if parsed > 0 else None


def _extract_script_create_user_intent(instruction: str) -> str:
    control_lines = {
        "请围绕剧本主档输入页生成候选，不要输出角色卡、线索包或完整剧情幕次。",
        "请尽量按字段返回：标题建议、题材建议、世界观建议、摘要建议。",
        "如有把握，可补充：最少人数建议、最多人数建议、时长建议。",
    }
    candidates: list[str] = []
    for raw_line in instruction.splitlines():
        line = _stringify(raw_line)
        if not line or line in control_lines:
            continue
        candidates.append(line)
    return candidates[-1] if candidates else "补一个更清晰的国风剧本主档候选。"


def _build_script_create_suggestions(payload: dict[str, Any]) -> list[str]:
    suggestions: list[str] = []
    title = _stringify(payload.get("title"))
    theme = _stringify(payload.get("theme"))
    world_type = _stringify(payload.get("worldType"))
    summary = _stringify(payload.get("summary"))
    player_count_min = _parse_positive_int(payload.get("playerCountMin"))
    player_count_max = _parse_positive_int(payload.get("playerCountMax"))
    duration = _parse_positive_int(payload.get("expectedDurationMinutes"))

    if title:
        suggestions.append(f"标题建议：{title}")
    if theme:
        suggestions.append(f"题材建议：{theme}")
    if world_type:
        suggestions.append(f"世界观建议：{world_type}")
    if summary:
        suggestions.append(f"摘要建议：{summary}")
    if player_count_min is not None:
        suggestions.append(f"最少人数建议：{player_count_min}")
    if player_count_max is not None:
        suggestions.append(f"最多人数建议：{player_count_max}")
    if duration is not None:
        suggestions.append(f"时长建议：{duration}")
    return suggestions


class ScriptCreateContextFormatterTool:

    def run(self, context: CreatorToolContext) -> None:
        payload = context.request.contextPayload or {}
        current_draft = payload.get("currentDraft") if isinstance(payload.get("currentDraft"), dict) else {}
        source_lines = [
            _stringify(context.request.sourceText),
            f"当前标题：{_stringify(current_draft.get('title')) or '待确认'}",
            f"当前题材：{_stringify(current_draft.get('theme')) or '待确认'}",
            f"当前世界观：{_stringify(current_draft.get('worldType')) or '待确认'}",
            f"当前摘要：{_stringify(current_draft.get('summary')) or '待确认'}",
            f"当前最少人数：{_stringify(current_draft.get('playerCountMin')) or '待确认'}",
            f"当前最多人数：{_stringify(current_draft.get('playerCountMax')) or '待确认'}",
            f"当前时长：{_stringify(current_draft.get('expectedDurationMinutes')) or '待确认'}",
        ]
        instruction_lines = [
            context.request.instruction,
            "请仅返回剧本主档候选，不要生成角色卡、线索包或完整剧情幕次。",
            "请聚焦字段：标题、题材、世界观、摘要、最少人数、最多人数、时长。",
        ]
        context.prepared_request = _clone_request(
            context.request,
            sourceText="\n".join(line for line in source_lines if line),
            instruction="\n".join(line for line in instruction_lines if line),
        )


class ScriptCreateJsonGeneratorTool:

    def run(self, context: CreatorToolContext) -> None:
        request = context.prepared_request or context.request
        context.raw_assist = context.adapter.generate_creator_assist(request, context.evidence)
        context.raw_suggestions = list(context.raw_assist.suggestions)
        context.risk_notes.extend(context.raw_assist.risk_notes)
        context.structured_payload.update(context.raw_assist.structured_payload)
        context.risk_flag = context.raw_assist.risk_flag
        context.confidence_level = context.raw_assist.confidence_level


class ScriptCreateSchemaValidatorTool:

    def run(self, context: CreatorToolContext) -> None:
        payload = dict(context.structured_payload)
        normalized = {
            "title": _stringify(payload.get("title")),
            "theme": _stringify(payload.get("theme")),
            "worldType": _stringify(payload.get("worldType")),
            "summary": _stringify(payload.get("summary")),
            "playerCountMin": _parse_positive_int(payload.get("playerCountMin")),
            "playerCountMax": _parse_positive_int(payload.get("playerCountMax")),
            "expectedDurationMinutes": _parse_positive_int(payload.get("expectedDurationMinutes")),
        }

        if not any(
            [
                normalized["title"],
                normalized["theme"],
                normalized["worldType"],
                normalized["summary"],
                normalized["playerCountMin"] is not None,
                normalized["playerCountMax"] is not None,
                normalized["expectedDurationMinutes"] is not None,
            ]
        ):
            intent = _extract_script_create_user_intent(context.request.instruction)
            normalized = {
                "title": "待确认主档候选",
                "theme": "",
                "worldType": _stringify(context.request.worldType) if _stringify(context.request.worldType) != "待确认" else "",
                "summary": f"围绕“{intent}”展开主档方向，可继续补充题材、人数与时长。",
                "playerCountMin": None,
                "playerCountMax": None,
                "expectedDurationMinutes": None,
            }
            context.risk_notes.append("模型结果缺少有效主档字段，已回退为最小主档候选。")

        if (
            normalized["playerCountMin"] is not None
            and normalized["playerCountMax"] is not None
            and normalized["playerCountMax"] < normalized["playerCountMin"]
        ):
            normalized["playerCountMax"] = normalized["playerCountMin"]
            context.risk_notes.append("模型返回的人数范围冲突，已自动按最小人数收口。")

        context.structured_payload = normalized
        context.suggestions = _build_script_create_suggestions(normalized)


class ScriptCreateRiskNotifierTool:

    def run(self, context: CreatorToolContext) -> None:
        context.risk_notes = list(dict.fromkeys(note for note in context.risk_notes if note))
        if not context.structured_payload.get("summary"):
            context.risk_notes.append("建议补充故事摘要，避免后续角色与线索生成缺少上下文。")
        if context.structured_payload.get("playerCountMin") is None or context.structured_payload.get("playerCountMax") is None:
            context.risk_notes.append("建议继续补充玩家人数范围，方便后续组队匹配和体验节奏控制。")
        if context.structured_payload.get("expectedDurationMinutes") is None:
            context.risk_notes.append("建议补充体验时长，避免创作链路缺少节奏边界。")
        context.risk_notes = list(dict.fromkeys(note for note in context.risk_notes if note))
