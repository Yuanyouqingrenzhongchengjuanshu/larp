from app.schemas.consistency import ConsistencyCheckRequest, ConsistencyCheckResponse


class ConsistencyService:
    CLOSED_SESSION_STATUSES = {"ENDED", "FINISHED", "已结束"}

    def check(self, request: ConsistencyCheckRequest) -> ConsistencyCheckResponse:
        issues: list[str] = []
        session_status = str(request.hardState.get("sessionStatus", "")).upper()
        hidden_clue_names = request.hardState.get("hiddenClueNames", [])
        current_stage_id = str(request.hardState.get("currentStageId", "")).upper()

        if not request.candidateReply.strip():
            issues.append("candidateReply 不能为空。")

        if session_status in self.CLOSED_SESSION_STATUSES:
            issues.append("会话已结束，不应继续推进剧情。")

        if any(
            isinstance(hidden_clue_name, str)
            and hidden_clue_name
            and hidden_clue_name in request.candidateReply
            for hidden_clue_name in hidden_clue_names
        ):
            issues.append("回复包含未解锁线索，存在状态冲突。")

        if current_stage_id == "STAGE-OPENING" and "结局" in request.candidateReply:
            issues.append("开场阶段不应直接给出终局信息。")

        passed = not issues
        fallback_reply = None
        if not passed:
            fallback_reply = "此局已进入收束阶段，当前仅可回顾已确认的事实。"
            if session_status not in self.CLOSED_SESSION_STATUSES:
                fallback_reply = "按当前局势，此事我尚无确证，只能先依已公开线索谨慎作答。"

        return ConsistencyCheckResponse(
            passed=passed,
            riskFlag="NONE" if passed else "STATE_CONFLICT",
            issues=issues,
            suggestedFallbackReply=fallback_reply,
        )
