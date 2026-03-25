from app.schemas.consistency import ConsistencyCheckRequest, ConsistencyCheckResponse


class ConsistencyService:
    CLOSED_SESSION_STATUSES = {"ENDED", "FINISHED", "已结束"}

    def check(self, request: ConsistencyCheckRequest) -> ConsistencyCheckResponse:
        issues: list[str] = []
        session_status = str(request.hardState.get("sessionStatus", "")).upper()

        if not request.candidateReply.strip():
            issues.append("candidateReply 不能为空。")

        if session_status in self.CLOSED_SESSION_STATUSES:
            issues.append("会话已结束，不应继续推进剧情。")

        passed = not issues
        fallback_reply = None
        if not passed:
            fallback_reply = "此局已进入收束阶段，当前仅可回顾已确认的事实。"

        return ConsistencyCheckResponse(
            passed=passed,
            riskFlag="LOW" if passed else "BLOCKED",
            issues=issues,
            suggestedFallbackReply=fallback_reply,
        )
