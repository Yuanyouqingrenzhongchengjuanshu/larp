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


def _read_string_list(value: Any) -> list[str]:
    if not isinstance(value, list):
        return []
    return [_stringify(item) for item in value if _stringify(item)]


def _extract_role_user_intent(instruction: str) -> str:
    control_lines = {
        "请只围绕单个角色输出候选，不要生成剧情幕次，不要输出与角色无关的内容。",
        "请尽量按字段给出：角色名称、公开设定、私有设定、说话风格、角色目标、禁忌边界。",
        "请仅返回单个角色候选，不要生成剧情幕次、线索包或主档摘要。",
        "请聚焦字段：角色名称、角色类型、公开设定、私有设定、说话风格、角色目标、禁忌边界。",
    }
    candidates: list[str] = []
    for raw_line in instruction.splitlines():
        line = _stringify(raw_line)
        if not line or line in control_lines:
            continue
        candidates.append(line)
    return candidates[-1] if candidates else "补一个更鲜明的国风角色候选。"


def _build_role_suggestions(payload: dict[str, Any]) -> list[str]:
    suggestions: list[str] = []
    if payload.get("roleName"):
        suggestions.append(f"角色名称：{payload['roleName']}")
    if payload.get("publicSetting"):
        suggestions.append(f"公开设定：{payload['publicSetting']}")
    if payload.get("privateSetting"):
        suggestions.append(f"私有设定：{payload['privateSetting']}")
    if payload.get("speakingStyle"):
        suggestions.append(f"说话风格：{payload['speakingStyle']}")
    if payload.get("goals"):
        suggestions.append(f"角色目标：{chr(10).join(payload['goals'])}")
    if payload.get("taboos"):
        suggestions.append(f"禁忌边界：{chr(10).join(payload['taboos'])}")
    return suggestions


class RoleContextFormatterTool:

    def run(self, context: CreatorToolContext) -> None:
        payload = context.request.contextPayload or {}
        current_role = payload.get("currentRole") if isinstance(payload.get("currentRole"), dict) else {}
        source_lines = [
            _stringify(context.request.sourceText),
            f"当前角色类型：{_stringify(current_role.get('roleType')) or '待确认'}",
            f"当前公开设定：{_stringify(current_role.get('publicSetting')) or '待确认'}",
            f"当前私有设定：{_stringify(current_role.get('privateSetting')) or '待确认'}",
            f"当前说话风格：{_stringify(current_role.get('speakingStyle')) or '待确认'}",
        ]
        instruction_lines = [
            context.request.instruction,
            "请仅返回单个角色候选，不要生成剧情幕次、线索包或主档摘要。",
            "请聚焦字段：角色名称、角色类型、公开设定、私有设定、说话风格、角色目标、禁忌边界。",
        ]
        context.prepared_request = _clone_request(
            context.request,
            sourceText="\n".join(line for line in source_lines if line),
            instruction="\n".join(line for line in instruction_lines if line),
        )


class RoleJsonGeneratorTool:

    def run(self, context: CreatorToolContext) -> None:
        request = context.prepared_request or context.request
        context.raw_assist = context.adapter.generate_creator_assist(request, context.evidence)
        context.raw_suggestions = list(context.raw_assist.suggestions)
        context.risk_notes.extend(context.raw_assist.risk_notes)
        context.structured_payload.update(context.raw_assist.structured_payload)
        context.risk_flag = context.raw_assist.risk_flag
        context.confidence_level = context.raw_assist.confidence_level


class RoleSchemaValidatorTool:

    def run(self, context: CreatorToolContext) -> None:
        payload = dict(context.structured_payload)
        role_type = _stringify(payload.get("roleType")).upper()
        normalized = {
            "roleName": _stringify(payload.get("roleName")),
            "roleType": role_type if role_type in {"AI_NPC", "PLAYER"} else "",
            "publicSetting": _stringify(payload.get("publicSetting")),
            "privateSetting": _stringify(payload.get("privateSetting")),
            "speakingStyle": _stringify(payload.get("speakingStyle")),
            "goals": _read_string_list(payload.get("goals")),
            "taboos": _read_string_list(payload.get("taboos")),
        }

        if not any(
            [
                normalized["roleName"],
                normalized["publicSetting"],
                normalized["privateSetting"],
                normalized["speakingStyle"],
                normalized["goals"],
                normalized["taboos"],
            ]
        ):
            intent = _extract_role_user_intent(context.request.instruction)
            current_role = context.request.contextPayload.get("currentRole", {}) if isinstance(context.request.contextPayload, dict) else {}
            fallback_role_type = _stringify(current_role.get("roleType")).upper()
            normalized = {
                "roleName": "待确认角色候选",
                "roleType": fallback_role_type if fallback_role_type in {"AI_NPC", "PLAYER"} else "PLAYER",
                "publicSetting": f"围绕“{intent}”塑造一个表里不一、与旧案强相关的关键角色。",
                "privateSetting": "",
                "speakingStyle": "克制沉稳",
                "goals": [],
                "taboos": [],
            }
            context.risk_notes.append("模型结果缺少有效角色字段，已回退为最小角色候选。")

        if not normalized["roleType"]:
            current_role = context.request.contextPayload.get("currentRole", {}) if isinstance(context.request.contextPayload, dict) else {}
            fallback_role_type = _stringify(current_role.get("roleType")).upper()
            normalized["roleType"] = fallback_role_type if fallback_role_type in {"AI_NPC", "PLAYER"} else "PLAYER"

        context.structured_payload = normalized
        context.suggestions = _build_role_suggestions(normalized)


class RoleRiskNotifierTool:

    def run(self, context: CreatorToolContext) -> None:
        context.risk_notes = list(dict.fromkeys(note for note in context.risk_notes if note))
        if not context.structured_payload.get("goals"):
            context.risk_notes.append("建议继续补充角色目标，避免后续剧情推进缺少驱动力。")
        if not context.structured_payload.get("taboos"):
            context.risk_notes.append("建议补充禁忌边界，方便多人互动时维持角色一致性。")
        context.risk_notes = list(dict.fromkeys(note for note in context.risk_notes if note))
