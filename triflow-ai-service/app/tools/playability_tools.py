from __future__ import annotations

from typing import Any

from app.tools.creator_tool_types import CreatorToolContext


def _stringify(value: Any) -> str:
    return str(value).strip() if value is not None else ""


def _as_dict(value: Any) -> dict[str, Any]:
    return value if isinstance(value, dict) else {}


def _as_list(value: Any) -> list[Any]:
    return value if isinstance(value, list) else []


def _read_int(value: Any) -> int:
    try:
        parsed = int(value)
    except (TypeError, ValueError):
        return 0
    return parsed if parsed > 0 else 0


def _read_first(payload: dict[str, Any], *keys: str) -> Any:
    for key in keys:
        value = payload.get(key)
        if value is not None and value != "":
            return value
    return None


def _read_items(payload: dict[str, Any], key: str) -> list[dict[str, Any]]:
    return [item for item in _as_list(payload.get(key)) if isinstance(item, dict)]


def _check(
    check_id: str,
    label: str,
    status: str,
    detail: str,
    fix_suggestion: str,
    points: int,
) -> dict[str, Any]:
    return {
        "id": check_id,
        "label": label,
        "status": status,
        "detail": detail,
        "fixSuggestion": fix_suggestion,
        "points": points,
    }


def _has_node_type(nodes: list[dict[str, Any]], expected: set[str]) -> bool:
    normalized_expected = {item.upper() for item in expected if item.isascii()}
    text_expected = {item for item in expected if not item.isascii()}
    for node in nodes:
        code_fields = [
            _stringify(node.get("nodeType")).upper(),
            _stringify(node.get("stage")).upper(),
            _stringify(node.get("nodeCode")).upper(),
        ]
        text_fields = " ".join(
            [
                _stringify(node.get("title")),
                _stringify(node.get("nodeTitle")),
                _stringify(node.get("summary")),
            ]
        )
        if any(value in normalized_expected for value in code_fields):
            return True
        if any(keyword in text_fields for keyword in text_expected):
            return True
    return False


def _role_drive_ready(role: dict[str, Any]) -> bool:
    return bool(
        _stringify(_read_first(role, "publicSetting", "publicProfile", "profile", "description"))
        and (
            _as_list(role.get("goals"))
            or _stringify(_read_first(role, "privateGoal", "privateObjective", "secretGoal"))
        )
    )


def _clue_is_verified(clue: dict[str, Any]) -> bool:
    return bool(
        _stringify(_read_first(clue, "title", "name", "clueTitle"))
        and _stringify(_read_first(clue, "visibilityRule", "visibility", "visibilityScope"))
        and _stringify(_read_first(clue, "verifyRule", "checkRule", "verificationRule"))
    )


def _branch_has_ending_trigger(branch: dict[str, Any]) -> bool:
    trigger_text = " ".join(
        [
            _stringify(branch.get("triggerRule")),
            _stringify(branch.get("condition")),
            _stringify(branch.get("branchTitle")),
            _stringify(branch.get("toNodeCode")),
            _stringify(branch.get("toNodeId")),
        ]
    )
    trigger_upper = trigger_text.upper()
    return (
        "结算" in trigger_text
        or "收束" in trigger_text
        or "指认" in trigger_text
        or "ENDING" in trigger_upper
        or "SETTLEMENT" in trigger_upper
    )


class PlayabilityEvaluatorTool:

    def run(self, context: CreatorToolContext) -> None:
        payload = context.request.contextPayload or {}
        script = _as_dict(payload.get("script"))
        workspace = _as_dict(payload.get("workspace"))

        roles = _read_items(workspace, "roleDefinitions")
        player_roles = [
            role for role in roles
            if _stringify(_read_first(role, "roleType", "type")).upper() == "PLAYER"
        ]
        npc_roles = [
            role for role in roles
            if _stringify(_read_first(role, "roleType", "type")).upper() in {"AI_NPC", "NPC"}
        ]
        nodes = _read_items(workspace, "plotNodes")
        branches = _read_items(workspace, "plotBranches")
        clues = _read_items(workspace, "clueDefinitions")

        player_count_min = _read_int(script.get("playerCountMin"))
        player_count_max = _read_int(script.get("playerCountMax"))
        expected_duration = _read_int(
            _read_first(script, "expectedDurationMinutes", "estimatedDuration", "durationMinutes")
        )

        checks: list[dict[str, Any]] = []

        main_ready = bool(
            _stringify(script.get("title"))
            and _stringify(script.get("summary"))
            and (player_count_min or player_count_max)
            and expected_duration
        )
        checks.append(_check(
            "script_profile",
            "主档边界",
            "PASS" if main_ready else "FAIL",
            "标题、摘要、人数和时长已形成创作边界。" if main_ready else "缺少标题、摘要或体验时长，玩家难以理解开局目标。",
            "补齐标题、摘要、玩家人数和预计时长。",
            15 if main_ready else 0,
        ))

        expected_players = player_count_min or player_count_max
        enough_players = expected_players > 0 and len(player_roles) >= expected_players
        player_roles_have_drives = all(_role_drive_ready(role) for role in player_roles)
        if not enough_players:
            player_status = "FAIL"
        elif player_roles_have_drives:
            player_status = "PASS"
        else:
            player_status = "WARN"
        checks.append(_check(
            "player_roles",
            "玩家角色",
            player_status,
            f"已配置 {len(player_roles)} 个玩家角色，目标人数为 {expected_players or '待确认'}。"
            if player_status == "PASS"
            else f"缺少足够玩家角色或角色目标，当前玩家角色 {len(player_roles)} 个。",
            "至少补齐目标人数对应的玩家角色，并为每人补公开设定、私密目标和禁忌。",
            20 if player_status == "PASS" else (10 if player_status == "WARN" else 0),
        ))

        if not npc_roles:
            npc_status = "FAIL"
        elif any(_role_drive_ready(role) for role in npc_roles):
            npc_status = "PASS"
        else:
            npc_status = "WARN"
        checks.append(_check(
            "npc_roles",
            "AI NPC 职责",
            npc_status,
            f"已配置 {len(npc_roles)} 个 AI NPC，可承接口供、验证或推进。" if npc_status == "PASS" else "AI NPC 职责不够明确。",
            "至少保留一名能投放口供或验证线索的 AI NPC，并写清目标与禁忌。",
            10 if npc_status == "PASS" else 5,
        ))

        has_opening = _has_node_type(nodes, {"OPENING", "开场"})
        has_investigation = _has_node_type(nodes, {"INVESTIGATION", "调查"})
        has_confrontation = _has_node_type(nodes, {"CONFRONTATION", "对质"})
        has_ending = _has_node_type(nodes, {"ENDING", "结算", "收束"})
        plot_status = "PASS" if has_opening and has_investigation and (has_confrontation or has_ending) else "FAIL"
        checks.append(_check(
            "plot_structure",
            "剧情阶段",
            plot_status,
            "已覆盖开场、调查和收束/对质阶段。" if plot_status == "PASS" else "缺少开场、调查、对质或收束中的关键阶段。",
            "补齐至少三段：开场导入、调查追问、对质/结算收束。",
            20 if plot_status == "PASS" else 0,
        ))

        ending_branch = any(_branch_has_ending_trigger(branch) for branch in branches)
        if len(branches) >= 2 and ending_branch:
            branch_status = "PASS"
        elif not ending_branch:
            branch_status = "FAIL"
        else:
            branch_status = "WARN"
        checks.append(_check(
            "branch_ending",
            "分支与结束条件",
            branch_status,
            "已有分支能把调查结果导向对质或结算。" if branch_status == "PASS" else "缺少能导向终局的分支或结束条件。",
            "补齐从调查到对质、从对质到结算的触发规则。",
            15 if branch_status == "PASS" else (7 if branch_status == "WARN" else 0),
        ))

        verified_clues = [
            clue for clue in clues
            if _clue_is_verified(clue)
        ]
        clue_status = "PASS" if len(verified_clues) >= max(2, min(expected_players or 3, 3)) else ("WARN" if verified_clues else "FAIL")
        checks.append(_check(
            "clue_chain",
            "线索链",
            clue_status,
            f"已有 {len(verified_clues)} 条具备揭示和验证规则的线索。" if clue_status == "PASS" else "缺少可验证线索链。",
            "至少补 2-3 条关键线索，并写清可见性和验证规则。",
            15 if clue_status == "PASS" else (7 if clue_status == "WARN" else 0),
        ))

        score = sum(int(check["points"]) for check in checks)
        failing_labels = [f"缺少{check['label']}" for check in checks if check["status"] == "FAIL"]
        warning_labels = [check["label"] for check in checks if check["status"] == "WARN"]
        hard_blocking_failures = [
            check for check in checks
            if check["id"] in {"script_profile", "player_roles", "npc_roles", "plot_structure", "branch_ending"}
            and check["status"] == "FAIL"
        ]
        grade = (
            "BLOCKED"
            if hard_blocking_failures
            else ("READY" if score >= 80 and not failing_labels else ("NEEDS_FIX" if score >= 60 else "BLOCKED"))
        )

        recommended_actions = [
            check["fixSuggestion"]
            for check in checks
            if check["status"] in {"FAIL", "WARN"}
        ][:4]
        if not recommended_actions:
            recommended_actions = ["可以提交审核；若要更适合答辩演示，可补充一条备用失败结局。"]

        demo_path = [
            "创作者填写主档、角色、剧情、线索",
            "发布页触发 AI 可玩性评估",
            "根据评估回到角色/剧情/线索页局部调整",
            "提交发布申请或直接保留草稿",
            "玩家组队进入大厅、匹配、开场、调查、对质、结算",
        ]

        context.operation_mode = "evaluate_only"
        context.confidence_level = "HIGH"
        context.risk_flag = "LOW" if grade == "READY" else ("MEDIUM" if grade == "NEEDS_FIX" else "HIGH")
        context.structured_payload = {
            "score": score,
            "grade": grade,
            "checks": checks,
            "missingSections": failing_labels + [f"需加强{label}" for label in warning_labels],
            "recommendedNextActions": recommended_actions,
            "demoPath": demo_path,
        }
        context.suggestions = [
            f"可玩性评分：{score}/100",
            f"评估等级：{grade}",
            "优先补齐：" + "；".join(recommended_actions),
        ]
        context.risk_notes = [
            f"{item['label']}：{item['detail']}"
            for item in checks
            if item["status"] in {"FAIL", "WARN"}
        ]
