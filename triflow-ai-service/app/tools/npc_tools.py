from __future__ import annotations

from typing import Any

from app.schemas.npc import NpcRespondRequest
from app.tools.npc_tool_types import NpcToolContext


PROGRESS_HINT_KEYWORDS = (
    "怎么推进",
    "如何推进",
    "下一步",
    "接下来",
    "没方向",
    "没有方向",
    "无从下手",
    "先查什么",
    "怎么办",
)

QUESTION_KEYWORDS = ("?", "？", "吗", "么", "何", "谁", "哪", "为何", "可曾", "是否", "怎么")

NPC_SCOPE_KEYWORDS = (
    "其他人",
    "别人",
    "旁人",
    "其他 npc",
    "其他NPC",
    "只有你",
    "你一个人",
    "谁来回复",
    "谁会回复",
    "谁会回应",
    "没人回",
    "没人回复",
)

VOICE_CHECK_KEYWORDS = ("有声音", "听得见", "听得到", "听见", "听到", "我说的话")

PUSHBACK_KEYWORDS = ("教我做事", "凭什么", "什么意思", "你算什么", "少教")

ROLE_PROMPT_KEYWORDS = (
    "来说",
    "说两句",
    "说几句",
    "说说",
    "要说",
    "回话",
    "交代",
    "讲讲",
)


def _model_dump(model: NpcRespondRequest) -> dict[str, Any]:
    if hasattr(model, "model_dump"):
        return model.model_dump()
    return model.dict()


def _clone_request(request: NpcRespondRequest, **updates: Any) -> NpcRespondRequest:
    payload = _model_dump(request)
    payload.update(updates)
    return NpcRespondRequest(**payload)


def _stringify(value: Any) -> str:
    return str(value).strip() if value is not None else ""


def _read_visible_clues(request: NpcRespondRequest) -> list[dict[str, str]]:
    raw_items = request.hardState.get("visibleClues", [])
    if not isinstance(raw_items, list):
        return []

    items: list[dict[str, str]] = []
    for raw_item in raw_items:
        if isinstance(raw_item, dict):
            title = _stringify(
                raw_item.get("title") or raw_item.get("name") or raw_item.get("clueId")
            )
            clue_id = _stringify(raw_item.get("clueId") or title)
            if title:
                items.append({"clueId": clue_id, "title": title})
            continue
        text = _stringify(raw_item)
        if text:
            items.append({"clueId": text, "title": text})
    return items


def _detect_matched_clue_titles(player_text: str, visible_clues: list[dict[str, str]]) -> list[str]:
    if not player_text:
        return []
    matches: list[str] = []
    for item in visible_clues:
        title = item.get("title", "")
        if title and title in player_text and title not in matches:
            matches.append(title)
    return matches


def _resolve_player_text(request: NpcRespondRequest) -> str:
    player_action = request.playerAction or {}
    return _stringify(
        player_action.get("content")
        or player_action.get("text")
        or request.hardState.get("playerInput")
    )


def _resolve_action_type(request: NpcRespondRequest, player_text: str) -> str:
    raw_action_type = _stringify(request.playerAction.get("actionType")).upper()
    if raw_action_type in {"SPEAK", "INSPECT", "USE_CLUE"}:
        return raw_action_type

    mode = _stringify(request.retrievalPolicy.get("mode")).upper()
    if mode == "CLUE_QUERY":
        if any(keyword in player_text for keyword in ("出示", "递给", "拿出", "线索")):
            return "USE_CLUE"
        return "INSPECT"
    return "SPEAK"


def _resolve_intent(action_type: str, player_text: str) -> str:
    if action_type == "USE_CLUE":
        return "CLUE_PRESENTATION"
    if any(keyword in player_text for keyword in NPC_SCOPE_KEYWORDS):
        return "NPC_SCOPE_QUESTION"
    if any(keyword in player_text for keyword in PROGRESS_HINT_KEYWORDS):
        return "PROGRESS_REQUEST"
    if action_type == "INSPECT":
        return "INVESTIGATION_REQUEST"
    if any(keyword in player_text for keyword in QUESTION_KEYWORDS):
        return "QUESTION"
    return "OPEN_DIALOGUE"


def _resolve_npc_role_name(request: NpcRespondRequest) -> str:
    return _stringify(
        request.outputConstraint.get("npcRoleName")
        or request.hardState.get("targetNpcRoleName")
        or _read_profile_value(request.hardState.get("targetNpcProfile"), "roleName")
        or "此人"
    )


def _read_profile(profile: Any) -> dict[str, Any]:
    return profile if isinstance(profile, dict) else {}


def _read_profile_value(profile: Any, key: str) -> str:
    return _stringify(_read_profile(profile).get(key))


def _read_profile_list(profile: Any, key: str) -> list[str]:
    value = _read_profile(profile).get(key)
    if isinstance(value, list):
        return [_stringify(item) for item in value if _stringify(item)]
    if isinstance(value, str) and value.strip():
        return [value.strip()]
    return []


def _trim_sentence(text: str) -> str:
    return text.strip(" 　。；;，,")


def _strip_addressed_role_name(player_text: str, npc_role_name: str) -> str:
    text = player_text.strip()
    if not text or not npc_role_name:
        return text
    for prefix in (
        npc_role_name,
        f"@{npc_role_name}",
        f"{npc_role_name}，",
        f"{npc_role_name},",
        f"{npc_role_name}：",
        f"{npc_role_name}:",
    ):
        if text.startswith(prefix):
            return text[len(prefix):].strip(" 　,，:：")
    return text


def _is_addressed_npc(player_text: str, npc_role_name: str) -> bool:
    return bool(npc_role_name and npc_role_name != "此人" and npc_role_name in player_text)


def _is_role_prompt(player_text: str, npc_role_name: str) -> bool:
    stripped = _strip_addressed_role_name(player_text, npc_role_name)
    if not _is_addressed_npc(player_text, npc_role_name):
        return False
    return any(keyword in stripped for keyword in ROLE_PROMPT_KEYWORDS)


def _compose_profile_grounded_reply(
    npc_role_name: str,
    target_profile: dict[str, Any],
    focus_clue_title: str,
    stage_name: str,
) -> str:
    public_setting = _trim_sentence(_read_profile_value(target_profile, "publicSetting"))
    speaking_style = _trim_sentence(_read_profile_value(target_profile, "speakingStyle"))
    goals = _read_profile_list(target_profile, "goals")
    taboos = _read_profile_list(target_profile, "taboos")
    focus_clue = focus_clue_title or "眼前线索"
    stage = stage_name or "眼下"
    role_anchor = public_setting or f"我只守着{stage}里自己亲眼见过的一段"
    goal = _trim_sentence(goals[0]) if goals else f"先把{focus_clue}问实"
    taboo = _trim_sentence(taboos[0]) if taboos else "不要替旁人定罪"
    style_hint = f"我说话{speaking_style}，" if speaking_style else ""
    role_prefix = "" if not npc_role_name or npc_role_name == "此人" else "我"
    return (
        f"“{role_prefix}只说自己担得住的一段：{role_anchor}。"
        f"{style_hint}{goal}可以查，但{taboo}；若要继续，先把{focus_clue}同我这段口供对上。”"
    )


def _compose_role_prompt_reply(
    npc_role_name: str,
    focus_clue_title: str,
    stage_name: str,
    target_profile: dict[str, Any] | None = None,
) -> str:
    focus_clue = focus_clue_title or "眼前线索"
    if npc_role_name == "账房老仆":
        return (
            "“我管账房锁钥，不敢乱攀人。昨夜门封像被人重贴过，值夜册那一行墨色也偏新；"
            "若要追，就先查谁在三更后碰过钥匙。”"
        )
    if npc_role_name == "掌灯侍女":
        return (
            "“我只管掌灯，不敢说人罪名。昨夜账房外的灯影确晃过一回，廊下有人停了半刻，"
            "衣角带潮，像是从雨廊那边来。”"
        )
    if npc_role_name == "更夫":
        return (
            f"“我值的是夜巡，不是断案。{focus_clue}若真有问题，就先对更点和巡牌去向；"
            "谁在三更后改了路，谁的话就先听不得全。”"
        )
    if target_profile:
        return _compose_profile_grounded_reply(npc_role_name, target_profile, focus_clue_title, stage_name)
    return (
        f"“我只说我这一处能担保的事。{stage_name or '眼下'}若要往前查，"
        f"先把{focus_clue}问实，莫把旁人的话都混成一团。”"
    )


def _quote_player_fragment(player_text: str) -> str:
    text = player_text.strip(" 　“”\"'")
    if not text:
        return "这句话"
    return f"“{text[:18]}...”" if len(text) > 18 else f"“{text}”"


def _compose_reply_policy(
    npc_role_name: str,
    action_type: str,
    intent: str,
    player_text: str,
    stage_name: str,
    matched_clue_titles: list[str],
    visible_clues: list[dict[str, str]],
    target_profile: dict[str, Any] | None = None,
) -> dict[str, Any]:
    focus_clue_title = matched_clue_titles[0] if matched_clue_titles else (
        visible_clues[0]["title"] if visible_clues else ""
    )
    visible_titles = [item["title"] for item in visible_clues]

    if intent == "PROGRESS_REQUEST":
        reply_text = (
            f"“此刻若想再往前推，不妨先从{focus_clue_title or '眼前已见的线索'}着手。"
            "能对上的先对时序，能冲突的先比口供，莫急着空口定人。”"
        )
        scene_action = {
            "actionType": "GUIDE_PLAYER",
            "reason": "NON_SPOILER_HINT",
            "focusClue": focus_clue_title,
            "focusStage": stage_name,
        }
        return {
            "responseGoal": "GUIDE_PLAYER",
            "focusClueTitle": focus_clue_title,
            "focusStageName": stage_name,
            "allowedClueTitles": visible_titles,
            "fallbackReplyText": reply_text,
            "fallbackSceneAction": scene_action,
        }

    if action_type == "USE_CLUE":
        clue_title = focus_clue_title or "这件线索"
        reply_text = (
            f"“这{clue_title}不是寻常交接能留下的物件。"
            "你们若要问出实情，须把它和今夜的口供一道对照，单看一面还不够。”"
        )
        scene_action = {
            "actionType": "REACT_TO_CLUE",
            "reason": "PLAYER_PRESENTED_CLUE",
            "focusClue": clue_title,
            "focusStage": stage_name,
        }
        return {
            "responseGoal": "REACT_TO_CLUE",
            "focusClueTitle": clue_title,
            "focusStageName": stage_name,
            "allowedClueTitles": visible_titles,
            "fallbackReplyText": reply_text,
            "fallbackSceneAction": scene_action,
        }

    if action_type == "INSPECT":
        reply_text = (
            "“若要细查，先别把线头撒得太开。"
            f"从{focus_clue_title or '现有线索'}往回核对{stage_name or '当下局势'}，比四处追问更稳。”"
        )
        scene_action = {
            "actionType": "ANSWER_INVESTIGATION",
            "reason": "FACT_GUIDANCE",
            "focusClue": focus_clue_title,
            "focusStage": stage_name,
        }
        return {
            "responseGoal": "ANSWER_INVESTIGATION",
            "focusClueTitle": focus_clue_title,
            "focusStageName": stage_name,
            "allowedClueTitles": visible_titles,
            "fallbackReplyText": reply_text,
            "fallbackSceneAction": scene_action,
        }

    if intent == "NPC_SCOPE_QUESTION":
        reply_text = (
            f"“此刻我只守着自己这一段口供。旁人的话，须拿{focus_clue_title or '眼前线索'}当面去逼，"
            f"他们才会露出破绽；你若问我，我只认我看见的那一截。”"
        )
        scene_action = {
            "actionType": "EXPLAIN_NPC_SCOPE",
            "reason": "PLAYER_ASKED_OTHER_NPCS",
            "focusClue": focus_clue_title,
            "focusStage": stage_name,
            "replyingNpcRoleName": npc_role_name,
        }
        return {
            "responseGoal": "EXPLAIN_NPC_SCOPE",
            "focusClueTitle": focus_clue_title,
            "focusStageName": stage_name,
            "allowedClueTitles": visible_titles,
            "fallbackReplyText": reply_text,
            "fallbackSceneAction": scene_action,
        }

    if any(keyword in player_text for keyword in VOICE_CHECK_KEYWORDS):
        reply_text = (
            f"“听得见。可今夜不是比谁嗓门高，话得扣在{focus_clue_title or '眼前线索'}上，"
            "旁人才接得住，也躲不开。”"
        )
    elif any(keyword in player_text for keyword in PUSHBACK_KEYWORDS):
        reply_text = (
            f"“我不敢教你做事。只是{stage_name or '眼下'}里证据还薄，若没有{focus_clue_title or '一件实证'}压住，"
            "谁开口都像是在试探。”"
        )
    elif _is_role_prompt(player_text, npc_role_name) or _is_addressed_npc(player_text, npc_role_name):
        reply_text = _compose_role_prompt_reply(
            npc_role_name,
            focus_clue_title,
            stage_name,
            target_profile or {},
        )
        scene_action = {
            "actionType": "ANSWER_ROLE_PROMPT",
            "reason": "PLAYER_ADDRESSED_NPC",
            "focusClue": focus_clue_title,
            "focusStage": stage_name,
            "replyingNpcRoleName": npc_role_name,
        }
        return {
            "responseGoal": "ANSWER_ROLE_PROMPT",
            "focusClueTitle": focus_clue_title,
            "focusStageName": stage_name,
            "allowedClueTitles": visible_titles,
            "fallbackReplyText": reply_text,
            "fallbackSceneAction": scene_action,
        }
    elif intent == "QUESTION":
        reply_text = (
            "“我只能说自己看见的一截，不能替旁人下结论。"
            f"先把{focus_clue_title or '现有线索'}问实，空处自然会露出来。”"
        )
    else:
        reply_text = (
            "“我听见了。"
            f"但这话要落到{focus_clue_title or '现有线索'}上才算数，莫急着把人一口咬死。”"
        )
    scene_action = {
        "actionType": "HOLD_SCENE",
        "reason": "WAIT_FOR_MORE_EVIDENCE",
        "focusClue": focus_clue_title,
        "focusStage": stage_name,
    }
    return {
        "responseGoal": "HOLD_SCENE",
        "focusClueTitle": focus_clue_title,
        "focusStageName": stage_name,
        "allowedClueTitles": visible_titles,
        "fallbackReplyText": reply_text,
        "fallbackSceneAction": scene_action,
    }


class NpcActionNormalizerTool:

    def run(self, context: NpcToolContext) -> None:
        request = context.request
        player_text = _resolve_player_text(request)
        action_type = _resolve_action_type(request, player_text)
        visible_clues = _read_visible_clues(request)
        matched_clue_titles = _detect_matched_clue_titles(player_text, visible_clues)
        context.normalized_action = {
            "actionType": action_type,
            "playerText": player_text,
            "intent": _resolve_intent(action_type, player_text),
            "matchedClueTitles": matched_clue_titles,
        }


class NpcReplyPolicyTool:

    def run(self, context: NpcToolContext) -> None:
        request = context.request
        visible_clues = _read_visible_clues(request)
        normalized_action = context.normalized_action
        context.reply_policy = _compose_reply_policy(
            npc_role_name=_resolve_npc_role_name(request),
            action_type=_stringify(normalized_action.get("actionType")).upper(),
            intent=_stringify(normalized_action.get("intent")),
            player_text=_stringify(normalized_action.get("playerText")),
            stage_name=_stringify(
                request.hardState.get("currentStageName") or request.hardState.get("currentStageId")
            ),
            matched_clue_titles=[
                _stringify(item) for item in normalized_action.get("matchedClueTitles", [])
                if _stringify(item)
            ],
            visible_clues=visible_clues,
            target_profile=_read_profile(request.hardState.get("targetNpcProfile")),
        )


class NpcRequestEnricherTool:

    def run(self, context: NpcToolContext) -> None:
        request = context.request
        output_constraint = dict(request.outputConstraint)
        output_constraint["toolkit"] = {
            "normalizedAction": context.normalized_action,
            "replyPolicy": context.reply_policy,
        }
        context.prepared_request = _clone_request(
            request,
            outputConstraint=output_constraint,
        )
