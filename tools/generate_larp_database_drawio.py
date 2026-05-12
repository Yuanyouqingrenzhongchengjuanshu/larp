from __future__ import annotations

from pathlib import Path
from xml.sax.saxutils import escape


ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "output" / "doc" / "revision-assets"
PDM_SCALE = 7 / 5


def xml(value: str) -> str:
    return escape(value, {'"': "&quot;"})


class Diagram:
    def __init__(self, name: str, width: int, height: int, scale: float = 1.0) -> None:
        self.name = name
        self.scale = scale
        self.width = self.s(width)
        self.height = self.s(height)
        self.cells: list[str] = [
            '<mxCell id="0" />',
            '<mxCell id="1" parent="0" />',
        ]
        self.next_id = 2

    def s(self, value: int | float) -> int:
        return int(round(value * self.scale))

    def _id(self, prefix: str) -> str:
        ident = f"{prefix}{self.next_id}"
        self.next_id += 1
        return ident

    def add_text(self, value: str, x: int, y: int, w: int, h: int, size: int = 26, bold: bool = False) -> str:
        ident = self._id("text")
        size = self.s(size)
        style = (
            "text;html=1;strokeColor=none;fillColor=none;align=center;verticalAlign=middle;"
            f"fontSize={size};fontFamily=Microsoft YaHei;"
        )
        if bold:
            style += "fontStyle=1;"
        self.cells.append(
            f'<mxCell id="{ident}" value="{xml(value)}" style="{style}" vertex="1" parent="1">'
            f'<mxGeometry x="{self.s(x)}" y="{self.s(y)}" width="{self.s(w)}" height="{self.s(h)}" as="geometry" />'
            "</mxCell>"
        )
        return ident

    def add_swimlane(self, value: str, x: int, y: int, w: int, h: int, fill: str, stroke: str) -> str:
        ident = self._id("lane")
        style = (
            f"swimlane;startSize={self.s(34)};html=1;rounded=0;collapsible=0;"
            f"fillColor={fill};strokeColor={stroke};fontColor=#111827;fontSize={self.s(16)};"
            "fontStyle=1;fontFamily=Microsoft YaHei;"
        )
        self.cells.append(
            f'<mxCell id="{ident}" value="{xml(value)}" style="{style}" vertex="1" parent="1">'
            f'<mxGeometry x="{self.s(x)}" y="{self.s(y)}" width="{self.s(w)}" height="{self.s(h)}" as="geometry" />'
            "</mxCell>"
        )
        return ident

    def add_entity(
        self,
        ident: str,
        title: str,
        subtitle: str,
        x: int,
        y: int,
        w: int = 210,
        h: int = 82,
        fill: str = "#dae8fc",
        stroke: str = "#6c8ebf",
    ) -> str:
        value = f"<b>{title}</b><br><font style='font-size:12px'>{subtitle}</font>"
        style = (
            "rounded=1;whiteSpace=wrap;html=1;arcSize=8;align=center;verticalAlign=middle;"
            f"fillColor={fill};strokeColor={stroke};fontColor=#111827;fontSize=15;"
            "fontFamily=Microsoft YaHei;spacing=8;"
        )
        self.cells.append(
            f'<mxCell id="{ident}" value="{xml(value)}" style="{style}" vertex="1" parent="1">'
            f'<mxGeometry x="{self.s(x)}" y="{self.s(y)}" width="{self.s(w)}" height="{self.s(h)}" as="geometry" />'
            "</mxCell>"
        )
        return ident

    def add_table(
        self,
        ident: str,
        title: str,
        fields: list[str],
        x: int,
        y: int,
        w: int = 260,
        h: int = 180,
        fill: str = "#f8fafc",
        stroke: str = "#475569",
        header: str = "#e2e8f0",
    ) -> str:
        body = "<br>".join(fields)
        table_w = self.s(w)
        table_h = self.s(h)
        header_h = self.s(34)
        field_y = self.s(38)
        field_h = table_h - self.s(42)
        style = (
            f"swimlane;startSize={header_h};html=1;rounded=0;collapsible=0;"
            f"fillColor={fill};strokeColor={stroke};fontColor=#111827;fontSize={self.s(14)};"
            "fontFamily=Consolas;fontStyle=1;"
        )
        self.cells.append(
            f'<mxCell id="{ident}" value="{xml(title)}" style="{style}" vertex="1" parent="1">'
            f'<mxGeometry x="{self.s(x)}" y="{self.s(y)}" width="{table_w}" height="{table_h}" as="geometry" />'
            "</mxCell>"
        )
        field_style = (
            "text;html=1;strokeColor=none;fillColor=none;align=left;verticalAlign=top;"
            f"fontSize={self.s(12)};fontFamily=Consolas;fontStyle=0;"
            f"spacing={self.s(8)};spacingTop={self.s(4)};pointerEvents=0;"
        )
        self.cells.append(
            f'<mxCell id="{ident}_fields" value="{xml(body)}" style="{field_style}" vertex="1" parent="{ident}">'
            f'<mxGeometry x="0" y="{field_y}" width="{table_w}" height="{field_h}" as="geometry" />'
            "</mxCell>"
        )
        return ident

    def add_edge(
        self,
        source: str,
        target: str,
        label: str = "",
        exit_x: float | None = None,
        exit_y: float | None = None,
        entry_x: float | None = None,
        entry_y: float | None = None,
        points: list[tuple[int, int]] | None = None,
        dashed: bool = False,
        er: bool = False,
    ) -> str:
        ident = self._id("edge")
        style = f"edgeStyle=orthogonalEdgeStyle;rounded=1;orthogonalLoop=1;jettySize=auto;html=1;fontSize={self.s(12)};fontFamily=Microsoft YaHei;"
        if dashed:
            style += "dashed=1;"
        if er:
            style += "endArrow=ERmany;startArrow=ERone;"
        else:
            style += "endArrow=block;endFill=1;"
        if exit_x is not None and exit_y is not None:
            style += f"exitX={exit_x};exitY={exit_y};exitDx=0;exitDy=0;"
        if entry_x is not None and entry_y is not None:
            style += f"entryX={entry_x};entryY={entry_y};entryDx=0;entryDy=0;"
        geometry = '<mxGeometry relative="1" as="geometry"'
        if points:
            geometry += "><Array as=\"points\">"
            geometry += "".join(f'<mxPoint x="{self.s(x)}" y="{self.s(y)}" />' for x, y in points)
            geometry += "</Array></mxGeometry>"
        else:
            geometry += " />"
        self.cells.append(
            f'<mxCell id="{ident}" value="{xml(label)}" style="{style}" edge="1" parent="1" '
            f'source="{source}" target="{target}">{geometry}</mxCell>'
        )
        return ident

    def render(self) -> str:
        cells = "\n        ".join(self.cells)
        return f"""<?xml version="1.0" encoding="UTF-8"?>
<mxfile host="drawio" version="26.0.0">
  <diagram name="{xml(self.name)}">
    <mxGraphModel dx="1600" dy="1000" grid="1" gridSize="10" guides="1" tooltips="1" connect="1" arrows="1" fold="1" page="1" pageScale="1" pageWidth="{self.width}" pageHeight="{self.height}" math="0" shadow="0">
      <root>
        {cells}
      </root>
    </mxGraphModel>
  </diagram>
</mxfile>
"""


def build_cdm() -> str:
    d = Diagram("CDM 概念数据模型", 1800, 1180)
    d.add_text("CDM 概念数据模型", 640, 28, 520, 44, 30, True)
    d.add_swimlane("创作定义域", 40, 100, 1720, 330, "#f8fbff", "#64748b")
    d.add_swimlane("匹配组局域", 40, 470, 1720, 250, "#f8fffa", "#64748b")
    d.add_swimlane("局内运行域", 40, 760, 1720, 330, "#fffdf5", "#64748b")

    blue_fill, blue_stroke = "#dbeafe", "#3b82f6"
    green_fill, green_stroke = "#dcfce7", "#16a34a"
    yellow_fill, yellow_stroke = "#fef3c7", "#d97706"

    d.add_entity("script", "剧本主档", "题材、人数、时长、发布状态", 120, 205, fill=blue_fill, stroke=blue_stroke)
    d.add_entity("version", "剧本版本", "可编辑 / 可发布的内容快照", 410, 205, fill=blue_fill, stroke=blue_stroke)
    d.add_entity("role", "角色", "玩家角色与 AI NPC 设定", 730, 130, fill=blue_fill, stroke=blue_stroke)
    d.add_entity("node", "剧情节点", "开场、调查、对质、结局", 730, 245, fill=blue_fill, stroke=blue_stroke)
    d.add_entity("branch", "剧情分支", "节点跳转与触发规则", 1030, 245, fill=blue_fill, stroke=blue_stroke)
    d.add_entity("clue", "线索", "可见性与验证规则", 1340, 245, fill=blue_fill, stroke=blue_stroke)

    d.add_entity("ticket", "匹配票据", "玩家发起匹配请求", 120, 555, fill=green_fill, stroke=green_stroke)
    d.add_entity("candidate", "候选局", "同剧本队列聚合玩家", 410, 555, fill=green_fill, stroke=green_stroke)
    d.add_entity("room", "游戏房间", "确定版本、人数和房间状态", 730, 555, fill=green_fill, stroke=green_stroke)
    d.add_entity("room_player", "房间玩家", "用户、座位、分配角色", 1030, 505, fill=green_fill, stroke=green_stroke)
    d.add_entity("room_npc", "房间 NPC 绑定", "NPC 角色与会话上下文", 1030, 620, fill=green_fill, stroke=green_stroke)

    d.add_entity("session", "剧情会话", "当前阶段和局内上下文", 410, 900, fill=yellow_fill, stroke=yellow_stroke)
    d.add_entity("stage", "阶段快照", "阶段状态、公开信息", 730, 800, fill=yellow_fill, stroke=yellow_stroke)
    d.add_entity("clue_state", "线索状态", "揭示、持有与验证状态", 730, 900, fill=yellow_fill, stroke=yellow_stroke)
    d.add_entity("branch_state", "分支状态", "触发记录与推进结果", 730, 1000, fill=yellow_fill, stroke=yellow_stroke)
    d.add_entity("event", "时间线事件", "玩家动作、NPC 回复、系统事件", 1030, 850, fill=yellow_fill, stroke=yellow_stroke)
    d.add_entity("settlement", "结算结果", "结局类型、阵营结果、角色结果", 1030, 985, fill=yellow_fill, stroke=yellow_stroke)

    d.add_edge("script", "version", "1:N", 1, 0.5, 0, 0.5, er=True)
    d.add_edge("version", "role", "定义", 1, 0.25, 0, 0.5, points=[(640, 170)], er=True)
    d.add_edge("version", "node", "编排", 1, 0.5, 0, 0.5, er=True)
    d.add_edge("node", "branch", "连接", 1, 0.5, 0, 0.5, er=True)
    d.add_edge("branch", "clue", "触发/揭示", 1, 0.5, 0, 0.5, dashed=True)

    d.add_edge("ticket", "candidate", "进入候选", 1, 0.5, 0, 0.5)
    d.add_edge("candidate", "room", "成局", 1, 0.5, 0, 0.5)
    d.add_edge("room", "room_player", "包含", 1, 0.3, 0, 0.5, er=True)
    d.add_edge("room", "room_npc", "绑定", 1, 0.7, 0, 0.5, er=True)
    d.add_edge("version", "room", "房间锁定版本", 0.5, 1, 0.5, 0, points=[(515, 450), (835, 450)])

    d.add_edge("room", "session", "创建会话", 0.5, 1, 0.5, 0, points=[(835, 735), (515, 735)])
    d.add_edge("session", "stage", "记录", 1, 0.2, 0, 0.5, er=True)
    d.add_edge("session", "clue_state", "维护", 1, 0.5, 0, 0.5, er=True)
    d.add_edge("session", "branch_state", "推进", 1, 0.8, 0, 0.5, er=True)
    d.add_edge("session", "event", "写入", 1, 0.35, 0, 0.5, er=True)
    d.add_edge("session", "settlement", "生成", 1, 0.75, 0, 0.5, er=True)
    return d.render()


def build_pdm() -> str:
    d = Diagram("PDM 物理数据模型", 2300, 1550, scale=PDM_SCALE)
    d.add_text("PDM 物理数据模型", 880, 26, 560, 44, 30, True)
    d.add_swimlane("创作定义表", 40, 100, 2220, 420, "#f8fbff", "#64748b")
    d.add_swimlane("匹配与房间表", 40, 570, 2220, 330, "#f8fffa", "#64748b")
    d.add_swimlane("局内运行表", 40, 960, 2220, 480, "#fffdf5", "#64748b")

    d.add_table("t_script", "script", [
        "PK script_id BIGINT",
        "title VARCHAR(128)",
        "theme VARCHAR(64)",
        "world_type VARCHAR(64)",
        "player_count_min INT",
        "player_count_max INT",
        "status TINYINT",
    ], 120, 190, header="#dbeafe")
    d.add_table("t_version", "script_version", [
        "PK version_id BIGINT",
        "FK script_id BIGINT",
        "version_no VARCHAR(32)",
        "release_status TINYINT",
        "content_snapshot JSON",
        "published_at DATETIME",
    ], 450, 190, header="#dbeafe")
    d.add_table("t_role", "script_role", [
        "PK role_id VARCHAR(64)",
        "FK version_id BIGINT",
        "role_type VARCHAR(32)",
        "role_name VARCHAR(64)",
        "public_setting TEXT",
        "private_setting TEXT",
    ], 820, 135, header="#dbeafe")
    d.add_table("t_node", "plot_node", [
        "PK node_id VARCHAR(64)",
        "FK version_id BIGINT",
        "node_type VARCHAR(32)",
        "stage_order INT",
        "summary TEXT",
        "trigger_rule TEXT",
    ], 820, 335, header="#dbeafe")
    d.add_table("t_branch", "plot_branch", [
        "PK branch_id VARCHAR(64)",
        "FK version_id BIGINT",
        "FK from_node_id VARCHAR(64)",
        "FK to_node_id VARCHAR(64)",
        "trigger_rule TEXT",
    ], 1190, 335, header="#dbeafe")
    d.add_table("t_clue", "plot_clue", [
        "PK clue_id VARCHAR(64)",
        "FK version_id BIGINT",
        "title VARCHAR(128)",
        "reveal_stage_id VARCHAR(64)",
        "visibility_rule TEXT",
        "verify_rule TEXT",
    ], 1560, 190, header="#dbeafe")

    d.add_table("t_ticket", "match_ticket", [
        "PK ticket_id BIGINT",
        "FK script_id BIGINT",
        "user_id BIGINT",
        "status VARCHAR(32)",
        "max_wait_seconds INT",
    ], 120, 655, h=165, header="#dcfce7")
    d.add_table("t_group", "match_group_result", [
        "PK group_id BIGINT",
        "FK script_id BIGINT",
        "room_size INT",
        "status VARCHAR(32)",
        "ticket_ids JSON",
    ], 450, 655, h=165, header="#dcfce7")
    d.add_table("t_room", "game_room", [
        "PK room_id BIGINT",
        "FK script_id BIGINT",
        "FK version_id BIGINT",
        "room_status VARCHAR(32)",
        "player_count INT",
    ], 820, 655, h=165, header="#dcfce7")
    d.add_table("t_room_player", "room_player", [
        "PK id BIGINT",
        "FK room_id BIGINT",
        "user_id BIGINT",
        "role_id VARCHAR(64)",
        "seat_no INT",
    ], 1190, 615, h=165, header="#dcfce7")
    d.add_table("t_room_npc", "room_npc_binding", [
        "PK id BIGINT",
        "FK room_id BIGINT",
        "npc_role_id VARCHAR(64)",
        "runtime_key VARCHAR(64)",
    ], 1190, 790, h=145, header="#dcfce7")

    d.add_table("t_session", "plot_session", [
        "PK session_id BIGINT",
        "FK room_id BIGINT",
        "FK version_id BIGINT",
        "current_stage_id VARCHAR(64)",
        "status VARCHAR(32)",
        "stage_snapshot JSON",
    ], 820, 1050, h=190, header="#fef3c7")
    d.add_table("t_stage", "session_stage_snapshot", [
        "PK snapshot_id BIGINT",
        "FK session_id BIGINT",
        "stage_id VARCHAR(64)",
        "stage_status VARCHAR(32)",
        "snapshot_json JSON",
    ], 450, 1120, h=170, header="#fef3c7")
    d.add_table("t_clue_state", "session_clue_state", [
        "PK id BIGINT",
        "FK session_id BIGINT",
        "clue_id VARCHAR(64)",
        "reveal_status VARCHAR(32)",
        "holder_user_id BIGINT",
    ], 1280, 990, h=165, header="#fef3c7")
    d.add_table("t_branch_state", "session_branch_state", [
        "PK id BIGINT",
        "FK session_id BIGINT",
        "branch_id VARCHAR(64)",
        "trigger_status VARCHAR(32)",
        "triggered_at DATETIME",
    ], 1280, 1180, h=165, header="#fef3c7")
    d.add_table("t_event", "session_event_log", [
        "PK event_id BIGINT",
        "FK session_id BIGINT",
        "actor_user_id BIGINT",
        "event_type VARCHAR(32)",
        "payload JSON",
    ], 1640, 990, h=165, header="#fef3c7")
    d.add_table("t_settlement", "session_settlement", [
        "PK settlement_id BIGINT",
        "FK session_id BIGINT",
        "ending_type VARCHAR(64)",
        "winner_side VARCHAR(64)",
        "result_json JSON",
    ], 1640, 1180, h=165, header="#fef3c7")

    d.add_edge("t_script", "t_version", "1:N", 1, 0.5, 0, 0.5, er=True)
    d.add_edge("t_version", "t_role", "1:N", 1, 0.25, 0, 0.5, er=True)
    d.add_edge("t_version", "t_node", "1:N", 1, 0.75, 0, 0.5, er=True)
    d.add_edge("t_node", "t_branch", "from/to", 1, 0.5, 0, 0.5, er=True)
    d.add_edge("t_version", "t_clue", "1:N", 0.5, 0, 0.5, 0, points=[(580, 145), (1690, 145)], er=True)

    d.add_edge("t_ticket", "t_group", "候选聚合", 1, 0.5, 0, 0.5)
    d.add_edge("t_group", "t_room", "成局", 1, 0.5, 0, 0.5)
    d.add_edge("t_room", "t_room_player", "1:N", 1, 0.35, 0, 0.5, er=True)
    d.add_edge("t_room", "t_room_npc", "1:N", 1, 0.75, 0, 0.5, er=True)
    d.add_edge("t_version", "t_room", "version_id", 0.5, 1, 0.5, 0, points=[(580, 550), (950, 550)])

    d.add_edge("t_room", "t_session", "创建", 0.5, 1, 0.5, 0)
    d.add_edge("t_session", "t_stage", "1:N", 0, 0.5, 1, 0.5, er=True)
    d.add_edge("t_session", "t_clue_state", "1:N", 1, 0.18, 0, 0.5, er=True)
    d.add_edge("t_session", "t_branch_state", "1:N", 1, 0.72, 0, 0.5, er=True)
    d.add_edge("t_clue_state", "t_event", "写入事件", 1, 0.5, 0, 0.5)
    d.add_edge("t_branch_state", "t_settlement", "生成结算", 1, 0.5, 0, 0.5)
    return d.render()


def main() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / "figure-cdm-professional.drawio").write_text(build_cdm(), encoding="utf-8")
    (OUT / "figure-pdm-professional.drawio").write_text(build_pdm(), encoding="utf-8")
    print(OUT / "figure-cdm-professional.drawio")
    print(OUT / "figure-pdm-professional.drawio")


if __name__ == "__main__":
    main()
