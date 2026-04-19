from __future__ import annotations

import re
from typing import Any

from app.schemas.creator_assist import CreatorAssistRequest
from app.tools.creator_tool_types import CreatorToolContext


PLOT_NODE_LABEL = "节点建议"
PLOT_BRANCH_LABEL = "分支建议"
PLOT_NODE_TYPE_LABEL = "节点类型"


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


def _read_context_list(value: Any) -> list[dict[str, Any]]:
    if not isinstance(value, list):
        return []
    items: list[dict[str, Any]] = []
    for item in value:
        if isinstance(item, dict):
            items.append(item)
    return items


def _normalize_labeled_suggestion(label: str, raw_value: str) -> str:
    candidate = raw_value.strip()
    if not candidate:
        return ""
    separator_index = max(candidate.find("："), candidate.find(":"))
    if separator_index >= 0 and candidate.startswith(label):
        candidate = candidate[separator_index + 1:].strip()
    return f"{label}：{candidate}" if candidate else ""


def _looks_like_plot_node_candidate(raw_value: str) -> bool:
    candidate = raw_value.strip()
    if not candidate:
        return False
    if re.match(r"^(建议|说明|风险提示|风险|备注|提示)[:：]?", candidate):
        return False
    if re.match(r"^第[\d一二三四五六七八九十百]+幕[:：]", candidate):
        return True
    if re.match(r"^(开场|调查|对峙|反转|结局)[:：]", candidate):
        return True
    return True


def _extract_plot_user_intent(instruction: str) -> str:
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
        line = _stringify(raw_line)
        if not line:
            continue
        if any(line.startswith(prefix) for prefix in control_prefixes):
            continue
        if line in control_lines:
            continue
        candidates.append(line)
    return candidates[-1] if candidates else "补一个承上启下的剧情节点。"


def _is_placeholder_or_echoed_plot_node(
    candidate: str,
    existing_node_summaries: set[str],
    existing_branch_rules: set[str],
) -> bool:
    cleaned = _stringify(candidate)
    if not cleaned:
        return True
    if cleaned in {"待补摘要", "待填写节点摘要", "待补触发规则"}:
        return True
    if cleaned in existing_node_summaries:
        return True
    if cleaned in existing_branch_rules:
        return True
    return False


class PlotContextFormatterTool:

    def run(self, context: CreatorToolContext) -> None:
        payload = context.request.contextPayload or {}
        nodes = _read_context_list(payload.get("nodes"))
        branches = _read_context_list(payload.get("branches"))
        operation_mode = _stringify(payload.get("operationMode")) or "append"
        target_node_id = _stringify(payload.get("targetNodeId"))
        insert_after_to_node_id = _stringify(payload.get("insertAfterToNodeId"))

        node_lines = [
            f"- 第{_stringify(node.get('stageOrder')) or '?'}幕 / {_stringify(node.get('nodeType')) or '待定'} / "
            f"{_stringify(node.get('nodeId')) or '未命名'}：{_stringify(node.get('summary')) or '待补摘要'}"
            for node in nodes
        ] or ["- 无已存在剧情节点"]
        branch_lines = [
            f"- {_stringify(branch.get('fromNodeId')) or '未命名'} -> {_stringify(branch.get('toNodeId')) or '未命名'}："
            f"{_stringify(branch.get('triggerRule')) or '待补触发规则'}"
            for branch in branches
        ] or ["- 无显式分支"]

        source_text = "\n".join(
            item for item in [
                _stringify(context.request.sourceText),
                "[当前剧情节点]",
                *node_lines,
                "[当前剧情分支]",
                *branch_lines,
            ] if item
        )
        instruction_lines = [
            context.request.instruction,
            f"scene: {context.request.scene or 'UNKNOWN'}",
            f"operationMode: {operation_mode}",
            f"targetNodeId: {target_node_id or 'NONE'}",
            f"insertAfterToNodeId: {insert_after_to_node_id or 'NONE'}",
            "只输出剧情候选，不要输出角色卡或线索包。",
            "建议字段只使用：节点建议、节点类型、分支建议。",
            "如果是 append，只补新增节点，不改写已有节点。",
        ]
        if operation_mode == "insert_after":
            instruction_lines.append("如果是 insert_after，只在目标节点后插入候选，并保持指定后继分支顺延。")
        context.prepared_request = _clone_request(
            context.request,
            sourceText=source_text,
            instruction="\n".join(line for line in instruction_lines if line),
        )


class PlotJsonGeneratorTool:

    def run(self, context: CreatorToolContext) -> None:
        request = context.prepared_request or context.request
        context.raw_assist = context.adapter.generate_creator_assist(request, context.evidence)
        context.raw_suggestions = list(context.raw_assist.suggestions)
        context.risk_notes.extend(context.raw_assist.risk_notes)
        context.operation_mode = context.raw_assist.operation_mode
        context.risk_flag = context.raw_assist.risk_flag
        context.confidence_level = context.raw_assist.confidence_level


class PlotSchemaValidatorTool:

    def run(self, context: CreatorToolContext) -> None:
        normalized: list[str] = []
        raw_suggestions = context.raw_suggestions or []
        payload = context.request.contextPayload or {}
        existing_node_summaries = {
            _stringify(item.get("summary"))
            for item in _read_context_list(payload.get("nodes"))
            if _stringify(item.get("summary"))
        }
        existing_branch_rules = {
            _stringify(item.get("triggerRule"))
            for item in _read_context_list(payload.get("branches"))
            if _stringify(item.get("triggerRule"))
        }
        skipped_unstructured = False
        filtered_placeholder_echo = False
        last_kept_item_is_node = False

        for raw_suggestion in raw_suggestions:
            suggestion = _stringify(raw_suggestion)
            if not suggestion:
                continue
            if PLOT_NODE_LABEL in suggestion:
                raw_node = _normalize_labeled_suggestion(PLOT_NODE_LABEL, suggestion)
                candidate_value = raw_node.split("：", 1)[1].strip() if "：" in raw_node else raw_node
                if _is_placeholder_or_echoed_plot_node(
                    candidate_value,
                    existing_node_summaries,
                    existing_branch_rules,
                ):
                    filtered_placeholder_echo = True
                    last_kept_item_is_node = False
                    continue
                candidate = raw_node
                last_kept_item_is_node = True
            elif PLOT_NODE_TYPE_LABEL in suggestion:
                if not last_kept_item_is_node:
                    continue
                candidate = _normalize_labeled_suggestion(PLOT_NODE_TYPE_LABEL, suggestion)
                last_kept_item_is_node = False
            elif PLOT_BRANCH_LABEL in suggestion:
                candidate = _normalize_labeled_suggestion(PLOT_BRANCH_LABEL, suggestion)
                last_kept_item_is_node = False
            elif _looks_like_plot_node_candidate(suggestion):
                if _is_placeholder_or_echoed_plot_node(
                    suggestion,
                    existing_node_summaries,
                    existing_branch_rules,
                ):
                    filtered_placeholder_echo = True
                    last_kept_item_is_node = False
                    continue
                candidate = _normalize_labeled_suggestion(PLOT_NODE_LABEL, suggestion)
                last_kept_item_is_node = True
            else:
                skipped_unstructured = True
                candidate = ""
                last_kept_item_is_node = False

            if candidate:
                normalized.append(candidate)

        if not any(item.startswith(PLOT_NODE_LABEL) for item in normalized):
            intent = _extract_plot_user_intent(context.request.instruction)
            normalized = [f"节点建议：围绕“{intent}”补足一个承上启下的剧情节点。"]
            if filtered_placeholder_echo:
                context.risk_notes.append("模型结果复用了占位文本或现有分支，已回退为最小剧情候选。")
            else:
                context.risk_notes.append("模型结果缺少有效节点字段，已回退为最小剧情候选。")
        elif skipped_unstructured:
            context.risk_notes.append("模型结果中存在未标注的说明文本，已忽略未结构化内容。")

        context.suggestions = normalized


class PlotMergeGuardTool:

    def run(self, context: CreatorToolContext) -> None:
        payload = context.request.contextPayload or {}
        operation_mode = context.operation_mode or _stringify(payload.get("operationMode")) or "append"
        context.operation_mode = operation_mode
        target_node_id = _stringify(payload.get("targetNodeId"))
        insert_after_to_node_id = _stringify(payload.get("insertAfterToNodeId"))

        if operation_mode == "append":
            context.risk_notes.append("当前按 append 模式生成，不会直接覆盖既有剧情。")
            return

        if operation_mode in {"insert_after", "rewrite_selected"} and not target_node_id:
            context.risk_flag = "MEDIUM"
            context.risk_notes.append("未提供目标节点，本次仅返回候选，不建议直接改写既有剧情。")
            return

        if operation_mode == "insert_after" and insert_after_to_node_id:
            context.risk_notes.append(f"当前为 insert_after 模式，将只顺延目标后继节点 {insert_after_to_node_id}。")

        if operation_mode == "rewrite_selected":
            context.risk_flag = "MEDIUM"
            context.risk_notes.append("当前为 rewrite_selected 模式，请只在确认目标节点后再采纳候选。")


class PlotRiskNotifierTool:

    def run(self, context: CreatorToolContext) -> None:
        deduped_notes = list(dict.fromkeys(note for note in context.risk_notes if note))
        context.risk_notes = deduped_notes
        if context.risk_flag == "LOW" and deduped_notes:
            context.risk_flag = "LOW"
        if not context.suggestions:
            context.confidence_level = "LOW"
