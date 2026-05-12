from __future__ import annotations

from html import escape
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
OUT_DIR = ROOT / "output" / "doc" / "revision-assets"
DRAWIO_PATH = OUT_DIR / "figure-module-interaction-professional.drawio"


class Drawio:
    def __init__(self) -> None:
        self.cells: list[str] = [
            '<mxCell id="0" />',
            '<mxCell id="1" parent="0" />',
        ]
        self.next_id = 2

    def _id(self, prefix: str) -> str:
        value = f"{prefix}{self.next_id}"
        self.next_id += 1
        return value

    @staticmethod
    def label(text: str) -> str:
        return escape(text).replace("\n", "&#xa;")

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
        value: str = "",
        style_extra: str = "",
        points: list[tuple[int, int]] | None = None,
        cell_id: str | None = None,
    ) -> str:
        cid = cell_id or self._id("e")
        style = (
            "edgeStyle=orthogonalEdgeStyle;rounded=0;orthogonalLoop=1;jettySize=auto;"
            "html=1;endArrow=block;endFill=1;strokeColor=#475569;strokeWidth=2;"
            f"fontFamily=Microsoft YaHei;fontSize=12;{style_extra}"
        )
        if points:
            point_xml = "".join(f'<mxPoint x="{x}" y="{y}" />' for x, y in points)
            geometry = f'<mxGeometry relative="1" as="geometry"><Array as="points">{point_xml}</Array></mxGeometry>'
        else:
            geometry = '<mxGeometry relative="1" as="geometry" />'
        self.cells.append(
            f'<mxCell id="{cid}" value="{self.label(value)}" style="{style}" edge="1" parent="1" '
            f'source="{source}" target="{target}">{geometry}</mxCell>'
        )
        return cid

    def save(self, path: Path) -> None:
        path.parent.mkdir(parents=True, exist_ok=True)
        xml = (
            '<?xml version="1.0" encoding="UTF-8"?>'
            '<mxfile host="drawio" version="26.0.0">'
            '<diagram name="系统模块交互图">'
            '<mxGraphModel dx="1400" dy="900" grid="1" gridSize="10" guides="1" tooltips="1" '
            'connect="1" arrows="1" fold="1" page="1" pageScale="1" pageWidth="1580" pageHeight="840" '
            'math="0" shadow="0">'
            "<root>"
            + "".join(self.cells)
            + "</root></mxGraphModel></diagram></mxfile>"
        )
        path.write_text(xml, encoding="utf-8")


def main() -> None:
    d = Drawio()

    title_style = (
        "text;html=1;strokeColor=none;fillColor=none;align=center;verticalAlign=middle;"
        "whiteSpace=wrap;rounded=0;fontFamily=Microsoft YaHei;fontSize=24;fontStyle=1;fontColor=#0f172a;"
    )
    lane_style = (
        "swimlane;startSize=30;horizontal=1;whiteSpace=wrap;html=1;rounded=0;"
        "fillColor=#f8fafc;strokeColor=#94a3b8;fontFamily=Microsoft YaHei;fontSize=14;"
        "fontStyle=1;fontColor=#334155;container=0;collapsible=0;recursiveResize=0;"
    )
    box_blue = (
        "rounded=1;arcSize=6;whiteSpace=wrap;html=1;fillColor=#e0f2fe;strokeColor=#0284c7;"
        "fontFamily=Microsoft YaHei;fontSize=14;fontColor=#0f172a;spacing=8;"
    )
    box_green = (
        "rounded=1;arcSize=6;whiteSpace=wrap;html=1;fillColor=#dcfce7;strokeColor=#16a34a;"
        "fontFamily=Microsoft YaHei;fontSize=14;fontColor=#0f172a;spacing=8;"
    )
    box_orange = (
        "rounded=1;arcSize=6;whiteSpace=wrap;html=1;fillColor=#ffedd5;strokeColor=#f97316;"
        "fontFamily=Microsoft YaHei;fontSize=14;fontColor=#0f172a;spacing=8;"
    )
    box_purple = (
        "rounded=1;arcSize=6;whiteSpace=wrap;html=1;fillColor=#ede9fe;strokeColor=#7c3aed;"
        "fontFamily=Microsoft YaHei;fontSize=14;fontColor=#0f172a;spacing=8;"
    )
    db_style = (
        "shape=cylinder3;whiteSpace=wrap;html=1;boundedLbl=1;backgroundOutline=1;size=12;"
        "fillColor=#f1f5f9;strokeColor=#475569;fontFamily=Microsoft YaHei;fontSize=14;"
        "fontColor=#0f172a;spacing=8;"
    )

    d.vertex("系统模块交互图", 40, 14, 1500, 34, title_style, "title")
    d.vertex("访问端", 40, 70, 230, 700, lane_style, "lane_access")
    d.vertex("统一入口", 300, 70, 220, 700, lane_style, "lane_entry")
    d.vertex("业务模块", 550, 70, 300, 700, lane_style, "lane_business")
    d.vertex("AI 能力", 890, 70, 285, 700, lane_style, "lane_ai")
    d.vertex("数据支撑", 1210, 70, 320, 700, lane_style, "lane_data")

    creator_web = d.vertex("创作者 Web\n剧本 / 角色 / 线索", 65, 165, 180, 66, box_blue, "creator_web")
    player_app = d.vertex("玩家 App\n匹配 / 局内互动", 65, 330, 180, 66, box_blue, "player_app")
    admin_web = d.vertex("管理员 Web\n审核 / 风控", 65, 495, 180, 66, box_blue, "admin_web")

    gateway = d.vertex("统一接口入口\n鉴权 / 路由\n参数校验", 325, 330, 170, 92, box_green, "gateway")
    creator_mod = d.vertex("创作管理模块\n剧本版本 / 角色 / 剧情图", 585, 135, 230, 80, box_green, "creator_mod")
    match_mod = d.vertex("匹配与房间模块\n票据 / 成局 / 角色分配", 585, 275, 230, 80, box_green, "match_mod")
    session_mod = d.vertex("剧情会话模块\n阶段推进 / 时间线 / 结算", 585, 415, 230, 80, box_green, "session_mod")
    admin_mod = d.vertex("审核与风控模块\n发布审核 / 风险事件", 585, 555, 230, 80, box_green, "admin_mod")

    ai_orch = d.vertex("AI 编排服务\n上下文组装 / 工具调用", 925, 140, 215, 80, box_purple, "ai_orch")
    npc = d.vertex("NPC 回复生成\n角色口吻 / 行动建议", 925, 290, 215, 80, box_purple, "npc")
    rag = d.vertex("RAG 记忆检索\n剧本知识 / 会话记忆", 925, 440, 215, 80, box_purple, "rag")
    safety = d.vertex("安全约束校验\n越界检测 / 风险提示", 925, 590, 215, 80, box_purple, "safety")

    mysql = d.vertex("MySQL\n剧本 / 房间 / 会话事实", 1255, 125, 220, 90, db_style, "mysql")
    redis = d.vertex("Redis\n匹配队列 / 在线态 / 热上下文", 1255, 275, 220, 90, db_style, "redis")
    vector = d.vertex("向量库 / 知识库\n语义记忆 / 国风素材", 1255, 425, 220, 90, db_style, "vector")
    files = d.vertex("素材与附件存储\n图片 / 音频 / 导出文件", 1255, 575, 220, 90, db_style, "files")

    # Main request flow.
    d.edge(creator_web, gateway, "", "exitX=1;exitY=0.5;entryX=0;entryY=0.2;")
    d.edge(player_app, gateway, "", "exitX=1;exitY=0.5;entryX=0;entryY=0.5;")
    d.edge(admin_web, gateway, "", "exitX=1;exitY=0.5;entryX=0;entryY=0.8;")
    d.edge(gateway, creator_mod, "", "exitX=1;exitY=0.2;entryX=0;entryY=0.5;")
    d.edge(gateway, match_mod, "", "exitX=1;exitY=0.4;entryX=0;entryY=0.5;")
    d.edge(gateway, session_mod, "", "exitX=1;exitY=0.6;entryX=0;entryY=0.5;")
    d.edge(gateway, admin_mod, "", "exitX=1;exitY=0.8;entryX=0;entryY=0.5;")
    d.edge(match_mod, session_mod, "", "exitX=0.5;exitY=1;entryX=0.5;entryY=0;")

    # AI collaboration.
    d.edge(creator_mod, ai_orch, "", "exitX=1;exitY=0.35;entryX=0;entryY=0.35;")
    d.edge(session_mod, ai_orch, "", "exitX=1;exitY=0.35;entryX=0;entryY=0.65;")
    d.edge(ai_orch, npc, "", "exitX=0.5;exitY=1;entryX=0.5;entryY=0;")
    d.edge(npc, rag, "", "exitX=0.5;exitY=1;entryX=0.5;entryY=0;")
    d.edge(rag, safety, "", "exitX=0.5;exitY=1;entryX=0.5;entryY=0;")

    # Data dependencies are intentionally summarized to keep the thesis figure readable.
    d.edge("lane_business", "lane_data", "业务数据读写", "exitX=1;exitY=0.92;entryX=0;entryY=0.92;dashed=1;", [(880, 720), (1200, 720)])
    d.edge(rag, vector, "", "exitX=1;exitY=0.5;entryX=0;entryY=0.5;")

    d.save(DRAWIO_PATH)
    print(DRAWIO_PATH)


if __name__ == "__main__":
    main()
