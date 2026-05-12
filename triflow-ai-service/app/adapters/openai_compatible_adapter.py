import json
import re
from abc import ABC
from typing import Any

from openai import APIConnectionError, APITimeoutError, OpenAI

from app.adapters.model_adapter import GeneratedCreatorAssist, GeneratedNpcReply, ModelAdapter
from app.core.config import Settings
from app.schemas.common import EvidenceRef, MemoryCandidate
from app.schemas.creator_assist import CreatorAssistRequest
from app.schemas.npc import NpcRespondRequest


class OpenAICompatibleAdapter(ModelAdapter, ABC):

    provider_name: str

    def __init__(self, settings: Settings) -> None:
        self.settings = settings
        self._client: OpenAI | None = None

    @property
    def model_name(self) -> str:
        raise NotImplementedError

    def generate_creator_assist(
        self,
        request: CreatorAssistRequest,
        evidence: list[EvidenceRef],
    ) -> GeneratedCreatorAssist:
        try:
            if self._is_plot_scene(request):
                return self._generate_plot_creator_assist(request, evidence)
            if self._is_script_create_scene(request):
                return self._generate_script_create_assist(request, evidence)
            if self._is_role_editor_scene(request):
                return self._generate_role_editor_assist(request, evidence)
            if self._is_clue_editor_scene(request):
                return self._generate_clue_editor_assist(request, evidence)
            if not self._is_configured():
                return self._fallback_creator_assist(request, evidence)

            prompt = self._build_creator_assist_prompt(request, evidence)
            content = self._chat(prompt)
            normalized_content = self._normalize_model_output(content)

            try:
                parsed = self._try_parse_json(normalized_content)
                suggestions = self._extract_suggestions(parsed)
                if suggestions:
                    return GeneratedCreatorAssist(suggestions=suggestions)
            except json.JSONDecodeError:
                pass

            line_suggestions = self._extract_suggestions_from_text(normalized_content)
            if line_suggestions:
                return GeneratedCreatorAssist(suggestions=line_suggestions)
        except Exception:
            return self._plot_fallback_or_default(request, evidence)

        return self._plot_fallback_or_default(request, evidence)

    def generate_npc_reply(
        self,
        request: NpcRespondRequest,
        evidence: list[EvidenceRef],
    ) -> GeneratedNpcReply:
        try:
            if not self._is_configured():
                return self._fallback_npc_reply(request, evidence)

            prompt = self._build_npc_prompt(request, evidence)
            content = self._chat(prompt)
            normalized_content = self._normalize_model_output(content)

            try:
                parsed = self._try_parse_json(normalized_content)
                reply_text = str(parsed.get("reply_text", "")).strip()
                scene_action = parsed.get("scene_action", {})
                raw_memory_candidates = parsed.get("memory_candidates", [])
                memory_candidates = [
                    MemoryCandidate(
                        summaryText=str(item.get("summary_text", "")).strip(),
                        memoryType=str(item.get("memory_type", "PLOT_SUMMARY")).strip(),
                        importance=float(item.get("importance", 0.5)),
                        tags=[str(tag) for tag in item.get("tags", [])],
                    )
                    for item in raw_memory_candidates
                    if isinstance(item, dict) and str(item.get("summary_text", "")).strip()
                ]
                if reply_text:
                    normalized_scene_action = scene_action if isinstance(scene_action, dict) else {}
                    return GeneratedNpcReply(
                        reply_text=self._ensure_npc_next_step_cue(
                            reply_text,
                            request,
                            normalized_scene_action,
                        ),
                        scene_action=normalized_scene_action,
                        memory_candidates=self._normalize_npc_memory_candidates(
                            memory_candidates,
                            request,
                            normalized_scene_action,
                        ),
                        risk_flag=str(parsed.get("risk_flag", "LOW")).strip() or "LOW",
                        confidence_level=str(parsed.get("confidence_level", "MEDIUM")).strip() or "MEDIUM",
                    )
            except (TypeError, ValueError, json.JSONDecodeError):
                pass

            if self._extract_reply_text(normalized_content):
                return self._fallback_npc_reply(request, evidence)
        except Exception:
            return self._fallback_npc_reply(request, evidence)

        return self._fallback_npc_reply(request, evidence)

    def _is_plot_scene(self, request: CreatorAssistRequest) -> bool:
        return str(request.scene or "").strip().upper() == "PLOT_EDITOR"

    def _is_script_create_scene(self, request: CreatorAssistRequest) -> bool:
        return str(request.scene or "").strip().upper() == "SCRIPT_CREATE"

    def _is_role_editor_scene(self, request: CreatorAssistRequest) -> bool:
        return str(request.scene or "").strip().upper() == "ROLE_EDITOR"

    def _is_clue_editor_scene(self, request: CreatorAssistRequest) -> bool:
        return str(request.scene or "").strip().upper() == "CLUE_EDITOR"

    def _generate_plot_creator_assist(
        self,
        request: CreatorAssistRequest,
        evidence: list[EvidenceRef],
    ) -> GeneratedCreatorAssist:
        if not self._is_configured():
            return self._fallback_plot_creator_assist(request, evidence)

        prompt = self._build_plot_creator_assist_prompt(request, evidence)
        content = self._chat_with_response_format_fallback(
            prompt,
            self._build_plot_response_format(),
        )
        normalized_content = self._normalize_model_output(content)
        parsed = self._try_parse_json(normalized_content)
        assist = self._extract_plot_creator_assist(parsed)
        return assist if assist.suggestions else self._fallback_plot_creator_assist(request, evidence)

    def _generate_script_create_assist(
        self,
        request: CreatorAssistRequest,
        evidence: list[EvidenceRef],
    ) -> GeneratedCreatorAssist:
        if not self._is_configured():
            return self._fallback_script_create_assist(request, evidence)

        prompt = self._build_script_create_prompt(request, evidence)
        content = self._chat_with_response_format_fallback(
            prompt,
            self._build_script_create_response_format(),
        )
        normalized_content = self._normalize_model_output(content)
        parsed = self._try_parse_json(normalized_content)
        assist = self._extract_script_create_assist(parsed)
        return assist if assist.structured_payload else self._fallback_script_create_assist(request, evidence)

    def _generate_role_editor_assist(
        self,
        request: CreatorAssistRequest,
        evidence: list[EvidenceRef],
    ) -> GeneratedCreatorAssist:
        if not self._is_configured():
            return self._fallback_role_editor_assist(request, evidence)

        prompt = self._build_role_editor_prompt(request, evidence)
        content = self._chat_with_response_format_fallback(
            prompt,
            self._build_role_editor_response_format(),
        )
        normalized_content = self._normalize_model_output(content)
        parsed = self._try_parse_json(normalized_content)
        assist = self._extract_role_editor_assist(parsed)
        return assist if assist.structured_payload else self._fallback_role_editor_assist(request, evidence)

    def _generate_clue_editor_assist(
        self,
        request: CreatorAssistRequest,
        evidence: list[EvidenceRef],
    ) -> GeneratedCreatorAssist:
        if not self._is_configured():
            return self._fallback_clue_editor_assist(request, evidence)

        prompt = self._build_clue_editor_prompt(request, evidence)
        content = self._chat_with_response_format_fallback(
            prompt,
            self._build_clue_editor_response_format(),
        )
        normalized_content = self._normalize_model_output(content)
        parsed = self._try_parse_json(normalized_content)
        assist = self._extract_clue_editor_assist(parsed)
        return assist if assist.structured_payload else self._fallback_clue_editor_assist(request, evidence)

    def _extract_plot_creator_assist(self, parsed: Any) -> GeneratedCreatorAssist:
        if not isinstance(parsed, dict):
            return GeneratedCreatorAssist(suggestions=[])

        suggestions: list[str] = []
        for item in parsed.get("nodes", []):
            if not isinstance(item, dict):
                continue
            summary = str(item.get("summary", "")).strip()
            node_type = str(item.get("nodeType", "")).strip()
            if summary:
                suggestions.append(f"节点建议：{summary}")
            if node_type:
                suggestions.append(f"节点类型：{node_type}")
        for item in parsed.get("branches", []):
            if isinstance(item, dict):
                trigger_rule = str(item.get("triggerRule", "")).strip()
                if trigger_rule:
                    suggestions.append(f"分支建议：{trigger_rule}")
            elif isinstance(item, str) and item.strip():
                suggestions.append(f"分支建议：{item.strip()}")
        risk_notes = self._extract_risk_notes(parsed)
        operation_mode = str(parsed.get("operationMode", "")).strip() or None
        return GeneratedCreatorAssist(
            suggestions=suggestions,
            risk_notes=risk_notes,
            operation_mode=operation_mode,
        )

    def _extract_script_create_assist(self, parsed: Any) -> GeneratedCreatorAssist:
        if not isinstance(parsed, dict):
            return GeneratedCreatorAssist(suggestions=[])

        structured_payload = {
            "title": str(parsed.get("title", "")).strip(),
            "theme": str(parsed.get("theme", "")).strip(),
            "worldType": str(parsed.get("worldType", "")).strip(),
            "summary": str(parsed.get("summary", "")).strip(),
            "playerCountMin": self._read_positive_int(parsed.get("playerCountMin")),
            "playerCountMax": self._read_positive_int(parsed.get("playerCountMax")),
            "expectedDurationMinutes": self._read_positive_int(parsed.get("expectedDurationMinutes")),
        }
        suggestions: list[str] = []
        if structured_payload["title"]:
            suggestions.append(f"标题建议：{structured_payload['title']}")
        if structured_payload["theme"]:
            suggestions.append(f"题材建议：{structured_payload['theme']}")
        if structured_payload["worldType"]:
            suggestions.append(f"世界观建议：{structured_payload['worldType']}")
        if structured_payload["summary"]:
            suggestions.append(f"摘要建议：{structured_payload['summary']}")
        if structured_payload["playerCountMin"] is not None:
            suggestions.append(f"最少人数建议：{structured_payload['playerCountMin']}")
        if structured_payload["playerCountMax"] is not None:
            suggestions.append(f"最多人数建议：{structured_payload['playerCountMax']}")
        if structured_payload["expectedDurationMinutes"] is not None:
            suggestions.append(f"时长建议：{structured_payload['expectedDurationMinutes']}")
        risk_notes = self._extract_risk_notes(parsed)
        return GeneratedCreatorAssist(
            suggestions=suggestions,
            risk_notes=risk_notes,
            structured_payload=structured_payload,
        )

    def _extract_role_editor_assist(self, parsed: Any) -> GeneratedCreatorAssist:
        if not isinstance(parsed, dict):
            return GeneratedCreatorAssist(suggestions=[])

        structured_payload = {
            "roleName": str(parsed.get("roleName", "")).strip(),
            "roleType": str(parsed.get("roleType", "")).strip(),
            "publicSetting": str(parsed.get("publicSetting", "")).strip(),
            "privateSetting": str(parsed.get("privateSetting", "")).strip(),
            "speakingStyle": str(parsed.get("speakingStyle", "")).strip(),
            "goals": self._extract_text_list(parsed, "goals"),
            "taboos": self._extract_text_list(parsed, "taboos"),
        }
        suggestions: list[str] = []
        if structured_payload["roleName"]:
            suggestions.append(f"角色名称：{structured_payload['roleName']}")
        if structured_payload["publicSetting"]:
            suggestions.append(f"公开设定：{structured_payload['publicSetting']}")
        if structured_payload["privateSetting"]:
            suggestions.append(f"私有设定：{structured_payload['privateSetting']}")
        if structured_payload["speakingStyle"]:
            suggestions.append(f"说话风格：{structured_payload['speakingStyle']}")
        if structured_payload["goals"]:
            suggestions.append(f"角色目标：{chr(10).join(structured_payload['goals'])}")
        if structured_payload["taboos"]:
            suggestions.append(f"禁忌边界：{chr(10).join(structured_payload['taboos'])}")
        risk_notes = self._extract_risk_notes(parsed)
        return GeneratedCreatorAssist(
            suggestions=suggestions,
            risk_notes=risk_notes,
            structured_payload=structured_payload,
        )

    def _extract_clue_editor_assist(self, parsed: Any) -> GeneratedCreatorAssist:
        if not isinstance(parsed, dict):
            return GeneratedCreatorAssist(suggestions=[])

        structured_payload = {
            "title": str(parsed.get("title", "")).strip(),
            "revealStageId": str(parsed.get("revealStageId", "")).strip(),
            "visibilityRule": str(parsed.get("visibilityRule", "")).strip(),
            "verifyRule": str(parsed.get("verifyRule", "")).strip(),
        }
        suggestions: list[str] = []
        if structured_payload["title"]:
            suggestions.append(f"线索标题：{structured_payload['title']}")
        if structured_payload["revealStageId"]:
            suggestions.append(f"揭示阶段：{structured_payload['revealStageId']}")
        if structured_payload["visibilityRule"]:
            suggestions.append(f"可见性规则：{structured_payload['visibilityRule']}")
        if structured_payload["verifyRule"]:
            suggestions.append(f"验证规则：{structured_payload['verifyRule']}")
        risk_notes = self._extract_risk_notes(parsed)
        return GeneratedCreatorAssist(
            suggestions=suggestions,
            risk_notes=risk_notes,
            structured_payload=structured_payload,
        )

    def _extract_risk_notes(self, parsed: Any) -> list[str]:
        if not isinstance(parsed, dict):
            return []

        return self._extract_text_list(parsed, "riskNotes")

    def _extract_text_list(self, parsed: Any, key: str) -> list[str]:
        if not isinstance(parsed, dict):
            return []

        raw_value = parsed.get(key, [])
        if isinstance(raw_value, str):
            return self._split_text_list(raw_value)
        if isinstance(raw_value, list):
            items: list[str] = []
            for item in raw_value:
                if isinstance(item, str):
                    items.extend(self._split_text_list(item))
                else:
                    normalized = str(item).strip()
                    if normalized:
                        items.append(normalized)
            return items
        return []

    def _split_text_list(self, value: str) -> list[str]:
        normalized = value.strip()
        if not normalized:
            return []
        lines = [line.strip() for line in normalized.splitlines() if line.strip()]
        return lines if len(lines) > 1 else [normalized]

    def _plot_fallback_or_default(
        self,
        request: CreatorAssistRequest,
        evidence: list[EvidenceRef],
    ) -> GeneratedCreatorAssist:
        if self._is_plot_scene(request):
            return self._fallback_plot_creator_assist(request, evidence)
        return self._fallback_creator_assist(request, evidence)

    def _build_plot_response_format(self) -> dict[str, Any]:
        return {
            "type": "json_schema",
            "json_schema": {
                "name": "plot_creator_assist",
                "strict": True,
                "schema": {
                    "type": "object",
                    "additionalProperties": False,
                    "properties": {
                        "operationMode": {
                            "type": "string",
                            "enum": ["append", "insert_after", "rewrite_selected"],
                        },
                        "nodes": {
                            "type": "array",
                            "items": {
                                "type": "object",
                                "additionalProperties": False,
                                "properties": {
                                    "summary": {"type": "string"},
                                    "nodeType": {
                                        "type": "string",
                                        "enum": ["OPENING", "INVESTIGATION", "CONFRONTATION", "TWIST", "ENDING"],
                                    },
                                },
                                "required": ["summary", "nodeType"],
                            },
                        },
                        "branches": {
                            "type": "array",
                            "items": {
                                "type": "object",
                                "additionalProperties": False,
                                "properties": {
                                    "triggerRule": {"type": "string"},
                                },
                                "required": ["triggerRule"],
                            },
                        },
                        "riskNotes": {
                            "type": "array",
                            "items": {"type": "string"},
                        },
                    },
                    "required": ["operationMode", "nodes", "branches", "riskNotes"],
                },
            },
        }

    def _build_script_create_response_format(self) -> dict[str, Any]:
        return {
            "type": "json_schema",
            "json_schema": {
                "name": "script_create_assist",
                "strict": True,
                "schema": {
                    "type": "object",
                    "additionalProperties": False,
                    "properties": {
                        "title": {"type": "string"},
                        "theme": {"type": "string"},
                        "worldType": {"type": "string"},
                        "summary": {"type": "string"},
                        "playerCountMin": {"type": ["integer", "null"]},
                        "playerCountMax": {"type": ["integer", "null"]},
                        "expectedDurationMinutes": {"type": ["integer", "null"]},
                        "riskNotes": {
                            "type": "array",
                            "items": {"type": "string"},
                        },
                    },
                    "required": [
                        "title",
                        "theme",
                        "worldType",
                        "summary",
                        "playerCountMin",
                        "playerCountMax",
                        "expectedDurationMinutes",
                        "riskNotes",
                    ],
                },
            },
        }

    def _build_role_editor_response_format(self) -> dict[str, Any]:
        return {
            "type": "json_schema",
            "json_schema": {
                "name": "role_editor_assist",
                "strict": True,
                "schema": {
                    "type": "object",
                    "additionalProperties": False,
                    "properties": {
                        "roleName": {"type": "string"},
                        "roleType": {"type": "string", "enum": ["AI_NPC", "PLAYER"]},
                        "publicSetting": {"type": "string"},
                        "privateSetting": {"type": "string"},
                        "speakingStyle": {"type": "string"},
                        "goals": {"type": "array", "items": {"type": "string"}},
                        "taboos": {"type": "array", "items": {"type": "string"}},
                        "riskNotes": {"type": "array", "items": {"type": "string"}},
                    },
                    "required": [
                        "roleName",
                        "roleType",
                        "publicSetting",
                        "privateSetting",
                        "speakingStyle",
                        "goals",
                        "taboos",
                        "riskNotes",
                    ],
                },
            },
        }

    def _build_clue_editor_response_format(self) -> dict[str, Any]:
        return {
            "type": "json_schema",
            "json_schema": {
                "name": "clue_editor_assist",
                "strict": True,
                "schema": {
                    "type": "object",
                    "additionalProperties": False,
                    "properties": {
                        "title": {"type": "string"},
                        "revealStageId": {"type": "string"},
                        "visibilityRule": {"type": "string"},
                        "verifyRule": {"type": "string"},
                        "riskNotes": {"type": "array", "items": {"type": "string"}},
                    },
                    "required": [
                        "title",
                        "revealStageId",
                        "visibilityRule",
                        "verifyRule",
                        "riskNotes",
                    ],
                },
            },
        }

    def _build_plot_creator_assist_prompt(
        self,
        request: CreatorAssistRequest,
        evidence: list[EvidenceRef],
    ) -> str:
        evidence_text = "\n".join(
            f"- [{item.source}] {item.snippet}" for item in evidence
        ) or "- 无额外证据"
        constraints = "\n".join(f"- {item}" for item in request.constraints) or "- 无"
        context_payload = request.contextPayload or {}
        operation_mode = str(context_payload.get("operationMode", "append")).strip() or "append"
        target_node_id = str(context_payload.get("targetNodeId", "")).strip() or "NONE"
        insert_after_to_node_id = str(context_payload.get("insertAfterToNodeId", "")).strip() or "NONE"
        return (
            "你正在为沉浸式国风剧本杀的剧情编排页生成候选。\n"
            "必须输出严格 JSON 对象，禁止输出任何额外说明。\n"
            "JSON 字段只允许：operationMode, nodes, branches, riskNotes。\n"
            "operationMode 为字符串；nodes 为数组，每项包含 summary, nodeType；"
            "branches 为数组，每项包含 triggerRule；riskNotes 为字符串数组。\n"
            "如果没有分支建议，branches 返回空数组。\n"
            "如果信息不足，返回最小可用节点，不要输出角色卡或线索包。\n"
            f"assistType: {request.assistType}\n"
            f"scene: {request.scene or 'PLOT_EDITOR'}\n"
            f"operationMode: {operation_mode}\n"
            f"targetNodeId: {target_node_id}\n"
            f"insertAfterToNodeId: {insert_after_to_node_id}\n"
            "如果 operationMode=insert_after，只允许在 targetNodeId 之后插入，并优先保持 insertAfterToNodeId 这条后继分支顺延。\n"
            "如果 operationMode=rewrite_selected，只允许改写目标节点，不要扩散到其他节点。\n"
            f"worldType: {request.worldType}\n"
            f"instruction: {request.instruction}\n"
            f"sourceText: {request.sourceText or '无'}\n"
            f"constraints:\n{constraints}\n"
            f"evidence:\n{evidence_text}\n"
        )

    def _build_script_create_prompt(
        self,
        request: CreatorAssistRequest,
        evidence: list[EvidenceRef],
    ) -> str:
        evidence_text = "\n".join(
            f"- [{item.source}] {item.snippet}" for item in evidence
        ) or "- 无额外证据"
        constraints = "\n".join(f"- {item}" for item in request.constraints) or "- 无"
        return (
            "你正在为沉浸式国风剧本杀平台的剧本主档输入页生成候选。\n"
            "必须输出严格 JSON 对象，禁止输出任何额外说明。\n"
            "JSON 字段只允许：title, theme, worldType, summary, playerCountMin, playerCountMax, expectedDurationMinutes, riskNotes。\n"
            "如果无法判断人数或时长，请返回 null；不要编造角色卡、线索包或完整剧情幕次。\n"
            f"assistType: {request.assistType}\n"
            f"scene: {request.scene or 'SCRIPT_CREATE'}\n"
            f"worldType: {request.worldType}\n"
            f"instruction: {request.instruction}\n"
            f"sourceText: {request.sourceText or '无'}\n"
            f"constraints:\n{constraints}\n"
            f"evidence:\n{evidence_text}\n"
        )

    def _build_role_editor_prompt(
        self,
        request: CreatorAssistRequest,
        evidence: list[EvidenceRef],
    ) -> str:
        evidence_text = "\n".join(
            f"- [{item.source}] {item.snippet}" for item in evidence
        ) or "- 无额外证据"
        constraints = "\n".join(f"- {item}" for item in request.constraints) or "- 无"
        return (
            "你正在为沉浸式国风剧本杀平台的角色设定页生成单个角色候选。\n"
            "必须输出严格 JSON 对象，禁止输出任何额外说明。\n"
            "JSON 字段只允许：roleName, roleType, publicSetting, privateSetting, speakingStyle, goals, taboos, riskNotes。\n"
            "不要输出完整剧情幕次、线索包或剧本主档摘要。\n"
            f"assistType: {request.assistType}\n"
            f"scene: {request.scene or 'ROLE_EDITOR'}\n"
            f"worldType: {request.worldType}\n"
            f"instruction: {request.instruction}\n"
            f"sourceText: {request.sourceText or '无'}\n"
            f"constraints:\n{constraints}\n"
            f"evidence:\n{evidence_text}\n"
        )

    def _build_clue_editor_prompt(
        self,
        request: CreatorAssistRequest,
        evidence: list[EvidenceRef],
    ) -> str:
        evidence_text = "\n".join(
            f"- [{item.source}] {item.snippet}" for item in evidence
        ) or "- 无额外证据"
        constraints = "\n".join(f"- {item}" for item in request.constraints) or "- 无"
        return (
            "你正在为沉浸式国风剧本杀平台的线索定义页生成单条线索候选。\n"
            "必须输出严格 JSON 对象，禁止输出任何额外说明。\n"
            "JSON 字段只允许：title, revealStageId, visibilityRule, verifyRule, riskNotes。\n"
            "不要输出完整剧情幕次、角色卡或剧本主档摘要。\n"
            f"assistType: {request.assistType}\n"
            f"scene: {request.scene or 'CLUE_EDITOR'}\n"
            f"worldType: {request.worldType}\n"
            f"instruction: {request.instruction}\n"
            f"sourceText: {request.sourceText or '无'}\n"
            f"constraints:\n{constraints}\n"
            f"evidence:\n{evidence_text}\n"
        )

    def _fallback_plot_creator_assist(
        self,
        request: CreatorAssistRequest,
        evidence: list[EvidenceRef],
    ) -> GeneratedCreatorAssist:
        first_hint = evidence[0].snippet if evidence else "沿着现有线索推进，不直接改写既有剧情。"
        instruction = self._extract_plot_fallback_instruction(request.instruction)
        context_payload = request.contextPayload or {}
        operation_mode = str(context_payload.get("operationMode", "append")).strip() or "append"
        insert_after_to_node_id = str(context_payload.get("insertAfterToNodeId", "")).strip()
        risk_notes = ["当前为本地回退结果，建议人工确认节点与分支后再采纳。"]
        if operation_mode == "insert_after" and insert_after_to_node_id:
            risk_notes.append(f"当前仅建议顺延目标后继节点 {insert_after_to_node_id}，不要同时改动其他分支。")
        return GeneratedCreatorAssist(
            suggestions=[
                f"节点建议：围绕“{instruction}”补一个承上启下的剧情节点。",
                "节点类型：INVESTIGATION",
                f"分支建议：优先遵守“{first_hint}”后再推进到下一幕。",
            ],
            risk_notes=risk_notes,
            operation_mode=operation_mode,
        )

    def _fallback_script_create_assist(
        self,
        request: CreatorAssistRequest,
        evidence: list[EvidenceRef],
    ) -> GeneratedCreatorAssist:
        intent = self._extract_script_create_fallback_instruction(request.instruction)
        structured_payload = {
            "title": "待确认主档候选",
            "theme": "",
            "worldType": request.worldType if request.worldType != "待确认" else "",
            "summary": f"围绕“{intent}”展开主档方向，可继续补充题材、人物关系和旧案冲突。",
            "playerCountMin": None,
            "playerCountMax": None,
            "expectedDurationMinutes": None,
        }
        suggestions = [
            "标题建议：待确认主档候选",
            f"摘要建议：{structured_payload['summary']}",
        ]
        if structured_payload["worldType"]:
            suggestions.append(f"世界观建议：{structured_payload['worldType']}")
        return GeneratedCreatorAssist(
            suggestions=suggestions,
            risk_notes=[
                "当前为本地回退结果，建议人工确认题材、人数与时长后再采纳。",
            ],
            structured_payload=structured_payload,
        )

    def _fallback_role_editor_assist(
        self,
        request: CreatorAssistRequest,
        evidence: list[EvidenceRef],
    ) -> GeneratedCreatorAssist:
        intent = self._extract_role_editor_fallback_instruction(request.instruction)
        role_type = "PLAYER"
        if isinstance(request.contextPayload, dict):
            current_role = request.contextPayload.get("currentRole")
            if isinstance(current_role, dict):
                candidate_role_type = str(current_role.get("roleType", "")).strip().upper()
                if candidate_role_type in {"AI_NPC", "PLAYER"}:
                    role_type = candidate_role_type
        structured_payload = {
            "roleName": "待确认角色候选",
            "roleType": role_type,
            "publicSetting": f"围绕“{intent}”塑造一个与旧案强相关、表里不一的关键角色。",
            "privateSetting": "",
            "speakingStyle": "克制沉稳" if role_type == "PLAYER" else "古雅含锋",
            "goals": [],
            "taboos": [],
        }
        return GeneratedCreatorAssist(
            suggestions=[
                "角色名称：待确认角色候选",
                f"公开设定：{structured_payload['publicSetting']}",
                f"说话风格：{structured_payload['speakingStyle']}",
            ],
            risk_notes=[
                "当前为本地回退结果，建议人工确认角色目标与禁忌边界后再采纳。",
            ],
            structured_payload=structured_payload,
        )

    def _fallback_clue_editor_assist(
        self,
        request: CreatorAssistRequest,
        evidence: list[EvidenceRef],
    ) -> GeneratedCreatorAssist:
        intent = self._extract_clue_editor_fallback_instruction(request.instruction)
        reveal_stage_id = ""
        if isinstance(request.contextPayload, dict):
            current_clue = request.contextPayload.get("currentClue")
            if isinstance(current_clue, dict):
                reveal_stage_id = str(current_clue.get("revealStageId", "")).strip()
        structured_payload = {
            "title": "待确认线索候选",
            "revealStageId": reveal_stage_id,
            "visibilityRule": f"围绕“{intent}”设置一个能串联旧案与当前场景的可见触发条件。",
            "verifyRule": "",
        }
        suggestions = [
            "线索标题：待确认线索候选",
            f"可见性规则：{structured_payload['visibilityRule']}",
        ]
        if structured_payload["revealStageId"]:
            suggestions.append(f"揭示阶段：{structured_payload['revealStageId']}")
        return GeneratedCreatorAssist(
            suggestions=suggestions,
            risk_notes=[
                "当前为本地回退结果，建议人工确认揭示阶段与验证规则后再采纳。",
            ],
            structured_payload=structured_payload,
        )

    def _extract_plot_fallback_instruction(self, instruction: str) -> str:
        control_prefixes = (
            "scene:",
            "operationMode:",
            "targetNodeId:",
            "insertAfterToNodeId:",
            "本次采纳方式：",
        )
        control_lines = {
            "只输出剧情候选，不要输出角色卡或线索包。",
            "建议字段只使用：节点建议、节点类型、分支建议。",
            "如果是 append，只补新增节点，不改写已有节点。",
            "如果是 insert_after，只在目标节点后插入候选，并保持指定后继分支顺延。",
            "请围绕剧情编排生成候选，不要输出角色卡或线索包。",
            "请尽量按字段返回：节点建议、节点类型、分支建议。",
        }
        candidates: list[str] = []
        for raw_line in instruction.splitlines():
            line = raw_line.strip()
            if not line:
                continue
            if any(line.startswith(prefix) for prefix in control_prefixes):
                continue
            if line in control_lines:
                continue
            candidates.append(line)
        if candidates:
            return candidates[-1]
        return "补一个承上启下的调查节点。"

    def _extract_script_create_fallback_instruction(self, instruction: str) -> str:
        control_lines = {
            "请围绕剧本主档输入页生成候选，不要输出角色卡、线索包或完整剧情幕次。",
            "请尽量按字段返回：标题建议、题材建议、世界观建议、摘要建议。",
            "如有把握，可补充：最少人数建议、最多人数建议、时长建议。",
            "请仅返回剧本主档候选，不要生成角色卡、线索包或完整剧情幕次。",
            "请聚焦字段：标题、题材、世界观、摘要、最少人数、最多人数、时长。",
        }
        candidates: list[str] = []
        for raw_line in instruction.splitlines():
            line = raw_line.strip()
            if not line or line in control_lines:
                continue
            candidates.append(line)
        if candidates:
            return candidates[-1]
        return "补一个更清晰的国风剧本主档候选。"

    def _extract_role_editor_fallback_instruction(self, instruction: str) -> str:
        control_lines = {
            "请只围绕单个角色输出候选，不要生成剧情幕次，不要输出与角色无关的内容。",
            "请尽量按字段给出：角色名称、公开设定、私有设定、说话风格、角色目标、禁忌边界。",
            "请仅返回单个角色候选，不要生成剧情幕次、线索包或主档摘要。",
            "请聚焦字段：角色名称、角色类型、公开设定、私有设定、说话风格、角色目标、禁忌边界。",
        }
        candidates: list[str] = []
        for raw_line in instruction.splitlines():
            line = raw_line.strip()
            if not line or line in control_lines:
                continue
            candidates.append(line)
        if candidates:
            return candidates[-1]
        return "补一个更鲜明的国风角色候选。"

    def _extract_clue_editor_fallback_instruction(self, instruction: str) -> str:
        control_lines = {
            "请围绕线索定义生成候选，不要输出完整剧情幕次或角色卡。",
            "请尽量按字段返回：线索标题、揭示阶段、可见性规则、验证规则。",
            "请仅返回单条线索候选，不要生成完整剧情幕次、角色卡或主档摘要。",
            "请聚焦字段：线索标题、揭示阶段、可见性规则、验证规则。",
        }
        candidates: list[str] = []
        for raw_line in instruction.splitlines():
            line = raw_line.strip()
            if not line or line in control_lines:
                continue
            candidates.append(line)
        if candidates:
            return candidates[-1]
        return "补一条能串联旧案与当前场景的关键线索。"

    def _read_positive_int(self, value: Any) -> int | None:
        if value in (None, ""):
            return None
        try:
            parsed = int(value)
        except (TypeError, ValueError):
            return None
        return parsed if parsed > 0 else None

    def _is_configured(self) -> bool:
        return bool(self.settings.openai_base_url and self.settings.openai_api_key and self.model_name)

    def _get_client(self) -> OpenAI:
        if self._client is None:
            self._client = OpenAI(
                api_key=self.settings.openai_api_key,
                base_url=self.settings.openai_base_url,
                timeout=self.settings.openai_timeout_seconds,
            )
        return self._client

    def _chat(self, prompt: str, response_format: dict[str, Any] | None = None) -> str:
        kwargs: dict[str, Any] = {
            "messages": [
                {
                    "role": "system",
                    "content": "你是沉浸式国风剧本杀平台的 AI 服务，只能依据输入上下文输出，信息不足时保守回答。",
                },
                {
                    "role": "user",
                    "content": prompt,
                },
            ],
            "model": self.model_name,
            "temperature": self.settings.openai_temperature,
        }
        if response_format is not None:
            kwargs["response_format"] = response_format

        response = self._get_client().chat.completions.create(**kwargs)
        message = response.choices[0].message if response.choices else None
        content = message.content if message else ""
        return content if isinstance(content, str) else ""

    def _chat_with_response_format_fallback(self, prompt: str, response_format: dict[str, Any]) -> str:
        try:
            return self._chat(prompt, response_format=response_format)
        except Exception as exc:
            if not self._should_retry_without_response_format(exc):
                raise
            return self._chat(prompt)

    def _should_retry_without_response_format(self, exc: Exception) -> bool:
        if isinstance(exc, (APITimeoutError, APIConnectionError, TimeoutError)):
            return False
        text = f"{type(exc).__name__}: {exc}".lower()
        if "timeout" in text or "timed out" in text or "connection" in text:
            return False
        return True

    def _normalize_model_output(self, content: str) -> str:
        if not content:
            return ""
        normalized = re.sub(r"<think>.*?</think>", "", content, flags=re.DOTALL | re.IGNORECASE).strip()
        fenced = re.search(r"```json\s*(.*?)\s*```", normalized, flags=re.DOTALL | re.IGNORECASE)
        if fenced:
            normalized = fenced.group(1).strip()
        normalized = re.sub(r",(\s*[}\]])", r"\1", normalized)
        return normalized.strip()

    def _try_parse_json(self, content: str) -> Any:
        if not content:
            raise json.JSONDecodeError("empty", content, 0)
        return json.loads(content)

    def _extract_suggestions(self, parsed: Any) -> list[str]:
        if isinstance(parsed, dict):
            direct = parsed.get("suggestions")
            if isinstance(direct, list):
                cleaned = [self._stringify_suggestion(item) for item in direct]
                return [item for item in cleaned if item]
            nested: list[str] = []
            for value in parsed.values():
                nested.extend(self._extract_suggestions(value))
            return nested
        if isinstance(parsed, list):
            nested: list[str] = []
            for item in parsed:
                nested.extend(self._extract_suggestions(item))
            return nested
        return []

    def _stringify_suggestion(self, value: Any) -> str:
        if isinstance(value, str):
            return value.strip()
        if isinstance(value, dict):
            if isinstance(value.get("content"), str):
                return value["content"].strip()
            if isinstance(value.get("summary"), str):
                return value["summary"].strip()
        return ""

    def _extract_suggestions_from_text(self, content: str) -> list[str]:
        for field_name in ("content", "suggestion", "summary", "reply_text"):
            content_matches = re.findall(rf'"{field_name}"\s*:\s*"([^"]+)"', content)
            if content_matches:
                return [item.strip() for item in content_matches if item.strip()][:4]

        lines = []
        for raw_line in content.splitlines():
            line = raw_line.strip().lstrip("-").lstrip("*").strip()
            line = line.strip().strip(",").strip().strip('"').strip()
            if line and line not in {"[", "]", "{", "}", "},", ","}:
                if line.lower().startswith("suggestions"):
                    continue
                if line.endswith(":"):
                    continue
                lines.append(line)
        return lines[:4]

    def _extract_reply_text(self, content: str) -> str:
        if not content:
            return ""
        parsed = content.strip()
        if parsed.startswith("{") or parsed.startswith("["):
            return ""
        return parsed.splitlines()[0].strip()

    def _build_creator_assist_prompt(
        self,
        request: CreatorAssistRequest,
        evidence: list[EvidenceRef],
    ) -> str:
        evidence_text = "\n".join(
            f"- [{item.source}] {item.snippet}" for item in evidence
        ) or "- 无额外证据"
        constraints = "\n".join(f"- {item}" for item in request.constraints) or "- 无"
        return (
            "请根据下面信息为剧本创作生成建议。\n"
            "要求：输出 JSON，对象中仅包含 suggestions 字段，值为 2-4 条字符串数组。\n"
            f"assistType: {request.assistType}\n"
            f"worldType: {request.worldType}\n"
            f"instruction: {request.instruction}\n"
            f"sourceText: {request.sourceText or '无'}\n"
            f"constraints:\n{constraints}\n"
            f"evidence:\n{evidence_text}\n"
        )

    def _build_npc_prompt(
        self,
        request: NpcRespondRequest,
        evidence: list[EvidenceRef],
    ) -> str:
        evidence_text = "\n".join(
            f"- [{item.source}] {item.snippet}" for item in evidence
        ) or "- 无额外证据"
        toolkit_payload = request.outputConstraint.get("toolkit", {})
        return (
            "请扮演剧本杀 NPC 并输出 JSON。\n"
            "字段必须包含：reply_text, scene_action, memory_candidates, risk_flag, confidence_level。\n"
            "memory_candidates 是数组，每项包含 summary_text, memory_type, importance, tags。\n"
            "你必须优先遵守 toolkit 中的动作解析、回复目标与不剧透限制。\n"
            f"npcRoleId: {request.npcRoleId}\n"
            f"playerAction: {json.dumps(request.playerAction, ensure_ascii=False)}\n"
            f"hardState: {json.dumps(request.hardState, ensure_ascii=False)}\n"
            f"recentContext: {json.dumps(request.recentContext, ensure_ascii=False)}\n"
            f"outputConstraint: {json.dumps(request.outputConstraint, ensure_ascii=False)}\n"
            f"toolkit: {json.dumps(toolkit_payload, ensure_ascii=False)}\n"
            f"evidence:\n{evidence_text}\n"
            "规则：保持国风表达；如果证据不足，明确保守；不要泄露未解锁线索。"
        )

    def _fallback_creator_assist(
        self,
        request: CreatorAssistRequest,
        evidence: list[EvidenceRef],
    ) -> GeneratedCreatorAssist:
        first_hint = evidence[0].snippet if evidence else "保持角色身份与时代语气一致。"
        return GeneratedCreatorAssist(
            suggestions=[
                f"围绕“{request.instruction}”补一段更具画面感的提示，避免现代口语。",
                f"创作时优先遵守：{first_hint}",
            ],
        )

    def _fallback_npc_reply(
        self,
        request: NpcRespondRequest,
        evidence: list[EvidenceRef],
    ) -> GeneratedNpcReply:
        toolkit = request.outputConstraint.get("toolkit", {})
        reply_policy = toolkit.get("replyPolicy", {}) if isinstance(toolkit, dict) else {}
        player_text = str(
            request.playerAction.get("content")
            or request.playerAction.get("text")
            or "此事容我细想。"
        )
        fallback_reply_text = str(reply_policy.get("fallbackReplyText", "")).strip()
        fallback_scene_action = reply_policy.get("fallbackSceneAction", {})
        scene_action = (
            fallback_scene_action
            if isinstance(fallback_scene_action, dict) and fallback_scene_action.get("actionType")
            else {"actionType": "HOLD_SCENE", "reason": "WAIT_FOR_MORE_EVIDENCE"}
        )
        memory_candidates = self._normalize_npc_memory_candidates([], request, scene_action)
        reply_text = (
            fallback_reply_text
            or f"此事我已记下。就你所言“{player_text}”，眼下只可依现有线索谨慎应对。"
        )
        return GeneratedNpcReply(
            reply_text=self._ensure_npc_next_step_cue(
                reply_text,
                request,
                scene_action,
            ),
            scene_action=scene_action,
            memory_candidates=memory_candidates,
            risk_flag="LOW",
            confidence_level="MEDIUM",
        )

    def _ensure_npc_next_step_cue(
        self,
        reply_text: str,
        request: NpcRespondRequest,
        scene_action: dict[str, Any],
    ) -> str:
        base_text = str(reply_text or "").strip()
        if not self._is_truthy(request.outputConstraint.get("includeNextStepInReply")):
            return base_text
        if not base_text or "下一步" in base_text:
            return base_text
        next_step = self._build_npc_next_step_cue(request, scene_action)
        if not next_step:
            return base_text
        return f"{base_text} 下一步：{next_step}"

    def _is_truthy(self, value: Any) -> bool:
        if isinstance(value, bool):
            return value
        if value is None:
            return False
        return str(value).strip().lower() in {"1", "true", "yes", "y", "on"}

    def _build_npc_next_step_cue(
        self,
        request: NpcRespondRequest,
        scene_action: dict[str, Any],
    ) -> str:
        toolkit = request.outputConstraint.get("toolkit", {})
        reply_policy = toolkit.get("replyPolicy", {}) if isinstance(toolkit, dict) else {}
        action_type = str(
            scene_action.get("actionType")
            or scene_action.get("action_type")
            or ""
        ).strip().upper()
        focus_clue = str(
            scene_action.get("focusClue")
            or reply_policy.get("focusClueTitle")
            or ""
        ).strip()
        focus_stage = str(
            scene_action.get("focusStage")
            or reply_policy.get("focusStageName")
            or request.hardState.get("currentStageName")
            or request.hardState.get("currentStageId")
            or ""
        ).strip()

        if action_type == "GUIDE_PLAYER":
            return f"先从{focus_clue or '现有线索'}着手，再向关键 NPC 发起调查。"
        if action_type == "ANSWER_INVESTIGATION":
            return f"继续围绕{focus_clue or '这条线索'}核对口供，把最冲突的一处先问实。"
        if action_type == "REACT_TO_CLUE":
            return f"把{focus_clue or '这条线索'}公开摆出来，再要求相关角色当场回应。"
        if action_type == "ADVANCE_PLOT":
            return f"顺着{focus_stage or '当前阶段'}继续追查，把新出现的矛盾尽快坐实。"
        return f"先补一条能落到实证的口供或线索，再继续推进{focus_stage or '当前阶段'}。"

    def _normalize_npc_memory_candidates(
        self,
        memory_candidates: list[MemoryCandidate],
        request: NpcRespondRequest,
        scene_action: dict[str, Any],
    ) -> list[MemoryCandidate]:
        normalized_candidates: list[MemoryCandidate] = []
        fallback_memory_type = self._resolve_npc_memory_type(scene_action)

        for candidate in memory_candidates:
            memory_type = self._normalize_npc_memory_type(candidate.memoryType, scene_action)
            normalized_candidates.append(
                MemoryCandidate(
                    summaryText=candidate.summaryText,
                    memoryType=memory_type,
                    importance=candidate.importance,
                    tags=list(candidate.tags),
                )
            )

        if normalized_candidates:
            return normalized_candidates

        player_text = str(
            request.playerAction.get("content")
            or request.playerAction.get("text")
            or "此事容我细想。"
        ).strip()
        focus_clue = str(scene_action.get("focusClue", "")).strip()
        action_type = str(scene_action.get("actionType", "HOLD_SCENE")).strip()
        summary_text = self._build_npc_memory_summary(
            fallback_memory_type,
            player_text,
            focus_clue,
        )
        return [
            MemoryCandidate(
                summaryText=summary_text,
                memoryType=fallback_memory_type,
                importance=0.7,
                tags=[
                    "npc",
                    "player_action",
                    action_type or "HOLD_SCENE",
                ],
            )
        ]

    def _normalize_npc_memory_type(self, memory_type: str, scene_action: dict[str, Any]) -> str:
        normalized = str(memory_type or "").strip().upper()
        if normalized and normalized not in {"ROLE_MEMORY", "CLUE_MEMORY", "PLOT_SUMMARY"}:
            return normalized
        return self._resolve_npc_memory_type(scene_action)

    def _resolve_npc_memory_type(self, scene_action: dict[str, Any]) -> str:
        action_type = str(
            scene_action.get("actionType")
            or scene_action.get("action_type")
            or ""
        ).strip().upper()
        return {
            "GUIDE_PLAYER": "PROGRESS_HINT",
            "ANSWER_INVESTIGATION": "INVESTIGATION_NOTE",
            "REACT_TO_CLUE": "CLUE_VERIFICATION",
            "ADVANCE_PLOT": "PROGRESS_HINT",
            "HOLD_STAGE": "ROLE_MEMORY",
            "HOLD_SCENE": "ROLE_MEMORY",
        }.get(action_type, "ROLE_MEMORY")

    def _build_npc_memory_summary(
        self,
        memory_type: str,
        player_text: str,
        focus_clue: str,
    ) -> str:
        focus_text = focus_clue or "当前线索"
        if memory_type == "PROGRESS_HINT":
            return f"NPC 给出无剧透推进建议：优先围绕{focus_text}继续核对。"
        if memory_type == "INVESTIGATION_NOTE":
            return f"玩家围绕“{player_text}”发起调查，NPC 给出可追查的事实方向。"
        if memory_type == "CLUE_VERIFICATION":
            return f"玩家出示或引用了{focus_text}，NPC 要求结合口供继续核验。"
        return f"NPC 记录了玩家提到的内容：{player_text}"
