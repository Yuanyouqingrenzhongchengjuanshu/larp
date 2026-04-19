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


def _extract_clue_user_intent(instruction: str) -> str:
    control_lines = {
        "请围绕线索定义生成候选，不要输出完整剧情幕次或角色卡。",
        "请尽量按字段返回：线索标题、揭示阶段、可见性规则、验证规则。",
        "请仅返回单条线索候选，不要生成完整剧情幕次、角色卡或主档摘要。",
        "请聚焦字段：线索标题、揭示阶段、可见性规则、验证规则。",
    }
    candidates: list[str] = []
    for raw_line in instruction.splitlines():
        line = _stringify(raw_line)
        if not line or line in control_lines:
            continue
        candidates.append(line)
    return candidates[-1] if candidates else "补一个能串联旧案与当前场景的关键线索候选。"


def _build_clue_suggestions(payload: dict[str, Any]) -> list[str]:
    suggestions: list[str] = []
    if payload.get("title"):
        suggestions.append(f"线索标题：{payload['title']}")
    if payload.get("revealStageId"):
        suggestions.append(f"揭示阶段：{payload['revealStageId']}")
    if payload.get("visibilityRule"):
        suggestions.append(f"可见性规则：{payload['visibilityRule']}")
    if payload.get("verifyRule"):
        suggestions.append(f"验证规则：{payload['verifyRule']}")
    return suggestions


class ClueContextFormatterTool:

    def run(self, context: CreatorToolContext) -> None:
        payload = context.request.contextPayload or {}
        current_clue = payload.get("currentClue") if isinstance(payload.get("currentClue"), dict) else {}
        source_lines = [
            _stringify(context.request.sourceText),
            f"当前线索标题：{_stringify(current_clue.get('title')) or '待确认'}",
            f"当前揭示阶段：{_stringify(current_clue.get('revealStageId')) or '待确认'}",
            f"当前可见性规则：{_stringify(current_clue.get('visibilityRule')) or '待确认'}",
            f"当前验证规则：{_stringify(current_clue.get('verifyRule')) or '待确认'}",
        ]
        instruction_lines = [
            context.request.instruction,
            "请仅返回单条线索候选，不要生成完整剧情幕次、角色卡或主档摘要。",
            "请聚焦字段：线索标题、揭示阶段、可见性规则、验证规则。",
        ]
        context.prepared_request = _clone_request(
            context.request,
            sourceText="\n".join(line for line in source_lines if line),
            instruction="\n".join(line for line in instruction_lines if line),
        )


class ClueJsonGeneratorTool:

    def run(self, context: CreatorToolContext) -> None:
        request = context.prepared_request or context.request
        context.raw_assist = context.adapter.generate_creator_assist(request, context.evidence)
        context.raw_suggestions = list(context.raw_assist.suggestions)
        context.risk_notes.extend(context.raw_assist.risk_notes)
        context.structured_payload.update(context.raw_assist.structured_payload)
        context.risk_flag = context.raw_assist.risk_flag
        context.confidence_level = context.raw_assist.confidence_level


class ClueSchemaValidatorTool:

    def run(self, context: CreatorToolContext) -> None:
        payload = dict(context.structured_payload)
        normalized = {
            "title": _stringify(payload.get("title")),
            "revealStageId": _stringify(payload.get("revealStageId")),
            "visibilityRule": _stringify(payload.get("visibilityRule")),
            "verifyRule": _stringify(payload.get("verifyRule")),
        }

        if not any(normalized.values()):
            intent = _extract_clue_user_intent(context.request.instruction)
            current_clue = context.request.contextPayload.get("currentClue", {}) if isinstance(context.request.contextPayload, dict) else {}
            normalized = {
                "title": "待确认线索候选",
                "revealStageId": _stringify(current_clue.get("revealStageId")),
                "visibilityRule": f"围绕“{intent}”设置一个与旧案相关的可见触发条件。",
                "verifyRule": "",
            }
            context.risk_notes.append("模型结果缺少有效线索字段，已回退为最小线索候选。")

        context.structured_payload = normalized
        context.suggestions = _build_clue_suggestions(normalized)


class ClueRiskNotifierTool:

    def run(self, context: CreatorToolContext) -> None:
        context.risk_notes = list(dict.fromkeys(note for note in context.risk_notes if note))
        if not context.structured_payload.get("revealStageId"):
            context.risk_notes.append("建议补充揭示阶段，避免线索投放时机不明确。")
        if not context.structured_payload.get("verifyRule"):
            context.risk_notes.append("建议补充验证规则，方便玩家确认线索真伪。")
        context.risk_notes = list(dict.fromkeys(note for note in context.risk_notes if note))
