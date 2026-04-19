from app.tools.npc_tool_types import NpcAssistTool
from app.tools.npc_tools import (
    NpcActionNormalizerTool,
    NpcReplyPolicyTool,
    NpcRequestEnricherTool,
)


class NpcToolRegistry:

    def __init__(self) -> None:
        self._pipeline: list[NpcAssistTool] = [
            NpcActionNormalizerTool(),
            NpcReplyPolicyTool(),
            NpcRequestEnricherTool(),
        ]

    def resolve(self) -> list[NpcAssistTool]:
        return list(self._pipeline)
