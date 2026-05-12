from __future__ import annotations

from html import escape
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
OUT_DIR = ROOT / "output" / "doc" / "revision-assets"
DRAWIO_PATH = OUT_DIR / "figure-cdm-concept-model.drawio"


class Drawio:
    def __init__(self) -> None:
        self.cells: list[str] = [
            '<mxCell id="0" />',
            '<mxCell id="1" parent="0" />',
        ]
        self.next_id = 2

    @staticmethod
    def label(text: str) -> str:
        return escape(text).replace("\n", "&#xa;")

    def _id(self, prefix: str) -> str:
        cid = f"{prefix}{self.next_id}"
        self.next_id += 1
        return cid

    def vertex(self, value: str, x: int, y: int, w: int, h: int, style: str, cell_id: str | None = None) -> str:
        cid = cell_id or self._id("v")
        self.cells.append(
            f'<mxCell id="{cid}" value="{self.label(value)}" style="{style}" vertex="1" parent="1">'
            f'<mxGeometry x="{x}" y="{y}" width="{w}" height="{h}" as="geometry" />'
            "</mxCell>"
        )
        return cid

    def edge(
        self,
        source: str,
        target: str,
        value: str,
        style_extra: str = "",
        points: list[tuple[int, int]] | None = None,
        cell_id: str | None = None,
    ) -> str:
        cid = cell_id or self._id("e")
        style = (
            "edgeStyle=orthogonalEdgeStyle;rounded=0;orthogonalLoop=1;jettySize=auto;"
            "html=1;endArrow=block;endFill=1;strokeColor=#334155;strokeWidth=2;"
            "fontFamily=Microsoft YaHei;fontSize=12;fontColor=#0f172a;labelBackgroundColor=#ffffff;"
            f"{style_extra}"
        )
        if points:
            point_xml = "".join(f'<mxPoint x="{x}" y="{y}" />' for x, y in points)
            geom = f'<mxGeometry relative="1" as="geometry"><Array as="points">{point_xml}</Array></mxGeometry>'
        else:
            geom = '<mxGeometry relative="1" as="geometry" />'
        self.cells.append(
            f'<mxCell id="{cid}" value="{self.label(value)}" style="{style}" edge="1" parent="1" '
            f'source="{source}" target="{target}">{geom}</mxCell>'
        )
        return cid

    def save(self, path: Path) -> None:
        path.parent.mkdir(parents=True, exist_ok=True)
        xml = (
            '<?xml version="1.0" encoding="UTF-8"?>'
            '<mxfile host="drawio" version="26.0.0">'
            '<diagram name="CDM 概念数据模型">'
            '<mxGraphModel dx="1500" dy="1000" grid="1" gridSize="10" guides="1" tooltips="1" '
            'connect="1" arrows="1" fold="1" page="1" pageScale="1" pageWidth="1500" pageHeight="1060" '
            'math="0" shadow="0"><root>'
            + "".join(self.cells)
            + "</root></mxGraphModel></diagram></mxfile>"
        )
        path.write_text(xml, encoding="utf-8")


def main() -> None:
    d = Drawio()

    title_style = (
        "text;html=1;strokeColor=none;fillColor=none;align=center;verticalAlign=middle;"
        "whiteSpace=wrap;fontFamily=Microsoft YaHei;fontSize=26;fontStyle=1;fontColor=#0f172a;"
    )
    group_style = (
        "swimlane;startSize=34;horizontal=1;whiteSpace=wrap;html=1;rounded=0;"
        "fillColor=#f8fafc;strokeColor=#94a3b8;fontFamily=Microsoft YaHei;fontSize=14;"
        "fontStyle=1;fontColor=#334155;container=0;collapsible=0;recursiveResize=0;"
    )
    actor_style = (
        "rounded=1;arcSize=8;whiteSpace=wrap;html=1;fillColor=#e0f2fe;strokeColor=#0284c7;"
        "fontFamily=Microsoft YaHei;fontSize=14;fontColor=#0f172a;spacing=8;"
    )
    entity_style = (
        "rounded=0;whiteSpace=wrap;html=1;fillColor=#dcfce7;strokeColor=#16a34a;"
        "fontFamily=Microsoft YaHei;fontSize=14;fontStyle=1;fontColor=#0f172a;spacing=8;"
    )
    runtime_style = (
        "rounded=0;whiteSpace=wrap;html=1;fillColor=#ede9fe;strokeColor=#7c3aed;"
        "fontFamily=Microsoft YaHei;fontSize=14;fontStyle=1;fontColor=#0f172a;spacing=8;"
    )
    rel_style = (
        "rhombus;whiteSpace=wrap;html=1;fillColor=#fff7ed;strokeColor=#f97316;"
        "fontFamily=Microsoft YaHei;fontSize=13;fontColor=#0f172a;spacing=6;"
    )

    d.vertex("CDM 概念数据模型", 30, 18, 1440, 36, title_style, "title")
    d.vertex("创作定义域", 35, 80, 1430, 350, group_style, "domain_authoring")
    d.vertex("匹配开局域", 35, 460, 1430, 210, group_style, "domain_match")
    d.vertex("局内运行域", 35, 700, 1430, 295, group_style, "domain_session")

    user = d.vertex("用户\n创作者 / 玩家 / 管理员", 70, 230, 150, 72, actor_style, "user")

    script = d.vertex("剧本作品", 310, 135, 150, 64, entity_style, "script")
    version = d.vertex("剧本版本", 555, 135, 150, 64, entity_style, "version")
    role = d.vertex("角色", 820, 105, 140, 56, entity_style, "role")
    node = d.vertex("剧情节点", 820, 185, 140, 56, entity_style, "node")
    clue = d.vertex("线索", 820, 265, 140, 56, entity_style, "clue")
    branch = d.vertex("剧情分支", 1085, 185, 140, 56, entity_style, "branch")
    review = d.vertex("发布审核", 1085, 105, 140, 56, entity_style, "review")

    ticket = d.vertex("匹配票据", 310, 540, 150, 58, runtime_style, "ticket")
    group = d.vertex("候选成局", 555, 540, 150, 58, runtime_style, "group")
    room = d.vertex("游戏房间", 800, 540, 150, 58, runtime_style, "room")
    member = d.vertex("房间成员", 1085, 540, 150, 58, runtime_style, "member")

    session = d.vertex("剧情会话", 555, 775, 150, 62, runtime_style, "session")
    snapshot = d.vertex("阶段快照", 310, 900, 145, 58, runtime_style, "snapshot")
    clue_state = d.vertex("线索状态", 555, 900, 145, 58, runtime_style, "clue_state")
    event = d.vertex("事件记录", 800, 900, 145, 58, runtime_style, "event")
    settlement = d.vertex("结算结果", 1085, 900, 145, 58, runtime_style, "settlement")

    # Authoring domain.
    d.edge(user, script, "1 创建 N", "exitX=1;exitY=0.15;entryX=0;entryY=0.5;")
    d.edge(script, version, "1 拥有 N", "exitX=1;exitY=0.5;entryX=0;entryY=0.5;")
    d.edge(version, role, "1 定义 N", "exitX=1;exitY=0.22;entryX=0;entryY=0.5;")
    d.edge(version, node, "1 编排 N", "exitX=1;exitY=0.50;entryX=0;entryY=0.5;")
    d.edge(version, clue, "1 配置 N", "exitX=1;exitY=0.78;entryX=0;entryY=0.5;")
    d.edge(node, branch, "1 触发 N", "exitX=1;exitY=0.5;entryX=0;entryY=0.5;")
    d.edge(branch, node, "N 指向 1", "exitX=0.5;exitY=1;entryX=0.5;entryY=1;", [(1155, 345), (890, 345)])
    d.edge(node, clue, "1 揭示 N", "exitX=0.5;exitY=1;entryX=0.5;entryY=0;")
    d.edge(version, review, "1 提交 N", "exitX=1;exitY=0.05;entryX=0;entryY=0.5;", [(745, 90), (1020, 90)])
    d.edge(user, review, "1 审核 N", "exitX=1;exitY=0.0;entryX=0;entryY=0.2;", [(235, 95), (1040, 95)])

    # Match and room domain.
    d.edge(user, ticket, "1 发起 N", "exitX=1;exitY=0.85;entryX=0;entryY=0.5;", [(235, 570)])
    d.edge(ticket, group, "N 组成 1", "exitX=1;exitY=0.5;entryX=0;entryY=0.5;")
    d.edge(group, room, "1 生成 1", "exitX=1;exitY=0.5;entryX=0;entryY=0.5;")
    d.edge(room, member, "1 包含 N", "exitX=1;exitY=0.5;entryX=0;entryY=0.5;")
    d.edge(member, role, "N 分配 1", "exitX=0.5;exitY=0;entryX=0.5;entryY=1;", [(1155, 490), (890, 490)])
    d.edge(room, version, "N 基于 1", "exitX=0.5;exitY=0;entryX=0.5;entryY=1;", [(875, 450), (630, 450)])
    d.edge(ticket, script, "N 选择 1", "exitX=0.5;exitY=0;entryX=0.5;entryY=1;", [(385, 450), (385, 225)])

    # Runtime session domain.
    d.edge(room, session, "1 开启 1", "exitX=0.5;exitY=1;entryX=1;entryY=0.2;", [(875, 725), (730, 725)])
    d.edge(session, snapshot, "1 产生 N", "exitX=0.15;exitY=1;entryX=0.5;entryY=0;")
    d.edge(session, clue_state, "1 维护 N", "exitX=0.5;exitY=1;entryX=0.5;entryY=0;")
    d.edge(session, event, "1 记录 N", "exitX=0.85;exitY=1;entryX=0.5;entryY=0;")
    d.edge(session, settlement, "1 形成 1", "exitX=1;exitY=0.75;entryX=0;entryY=0.5;")
    d.edge(clue_state, clue, "N 对应 1", "exitX=0.5;exitY=0;entryX=0.5;entryY=1;", [(630, 690), (890, 690)])
    d.edge(snapshot, node, "N 对应 1", "exitX=0.5;exitY=0;entryX=0;entryY=0.5;", [(380, 690), (770, 690), (770, 215)])

    # Small legend.
    d.vertex("说明：CDM 只表达业务概念实体、关系和基数；不展示字段类型、数据库表名和物理存储。", 310, 1010, 920, 30, title_style, "note")

    d.save(DRAWIO_PATH)
    print(DRAWIO_PATH)


if __name__ == "__main__":
    main()
