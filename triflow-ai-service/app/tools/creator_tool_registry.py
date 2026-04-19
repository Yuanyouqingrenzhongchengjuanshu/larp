from app.tools.clue_tools import (
    ClueContextFormatterTool,
    ClueJsonGeneratorTool,
    ClueRiskNotifierTool,
    ClueSchemaValidatorTool,
)
from app.tools.creator_tool_types import CreatorAssistTool
from app.tools.plot_tools import (
    PlotContextFormatterTool,
    PlotJsonGeneratorTool,
    PlotMergeGuardTool,
    PlotRiskNotifierTool,
    PlotSchemaValidatorTool,
)
from app.tools.playability_tools import PlayabilityEvaluatorTool
from app.tools.role_tools import (
    RoleContextFormatterTool,
    RoleJsonGeneratorTool,
    RoleRiskNotifierTool,
    RoleSchemaValidatorTool,
)
from app.tools.script_create_tools import (
    ScriptCreateContextFormatterTool,
    ScriptCreateJsonGeneratorTool,
    ScriptCreateRiskNotifierTool,
    ScriptCreateSchemaValidatorTool,
)


class CreatorToolRegistry:

    def __init__(self) -> None:
        self._pipelines: dict[str, list[CreatorAssistTool]] = {
            "CLUE_EDITOR": [
                ClueContextFormatterTool(),
                ClueJsonGeneratorTool(),
                ClueSchemaValidatorTool(),
                ClueRiskNotifierTool(),
            ],
            "ROLE_EDITOR": [
                RoleContextFormatterTool(),
                RoleJsonGeneratorTool(),
                RoleSchemaValidatorTool(),
                RoleRiskNotifierTool(),
            ],
            "SCRIPT_CREATE": [
                ScriptCreateContextFormatterTool(),
                ScriptCreateJsonGeneratorTool(),
                ScriptCreateSchemaValidatorTool(),
                ScriptCreateRiskNotifierTool(),
            ],
            "PLOT_EDITOR": [
                PlotContextFormatterTool(),
                PlotJsonGeneratorTool(),
                PlotSchemaValidatorTool(),
                PlotMergeGuardTool(),
                PlotRiskNotifierTool(),
            ],
            "PLAYABILITY_EVALUATION": [
                PlayabilityEvaluatorTool(),
            ],
        }

    def resolve(self, scene: str | None) -> list[CreatorAssistTool]:
        if not scene:
            return []
        return self._pipelines.get(scene.upper(), [])
