from __future__ import annotations

import math
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont


ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "output" / "doc" / "revision-assets" / "figure-cdm-powerdesigner-style.png"

FONT_SIMSUN = Path("C:/Windows/Fonts/simsun.ttc")
FONT_MSYH = Path("C:/Windows/Fonts/msyh.ttc")
FONT_MSYH_BOLD = Path("C:/Windows/Fonts/msyhbd.ttc")


def font(size: int, bold: bool = False) -> ImageFont.FreeTypeFont:
    path = FONT_MSYH_BOLD if bold and FONT_MSYH_BOLD.exists() else FONT_SIMSUN
    if not path.exists():
        path = FONT_MSYH if FONT_MSYH.exists() else path
    if path.exists():
        return ImageFont.truetype(str(path), size=size)
    return ImageFont.load_default()


F_TITLE = font(60, True)
F_HEADER = font(38, True)
F_ATTR = font(32)
F_REL = font(30)
F_CARD = font(28)

CANVAS_W = 2860
CANVAS_H = 2680


def text_wh(draw: ImageDraw.ImageDraw, text: str, fnt: ImageFont.ImageFont) -> tuple[int, int]:
    box = draw.textbbox((0, 0), text, font=fnt)
    return box[2] - box[0], box[3] - box[1]


def center_text(
    draw: ImageDraw.ImageDraw,
    box: tuple[int, int, int, int],
    text: str,
    fnt: ImageFont.ImageFont,
    fill: str = "#111827",
) -> None:
    x1, y1, x2, y2 = box
    w, h = text_wh(draw, text, fnt)
    draw.text((x1 + (x2 - x1 - w) / 2, y1 + (y2 - y1 - h) / 2 - 1), text, font=fnt, fill=fill)


class Entity:
    def __init__(self, name: str, x: int, y: int, w: int, attrs: list[str], pk: str) -> None:
        self.name = name
        self.x = x
        self.y = y
        self.w = w
        self.attrs = attrs
        self.pk = pk
        self.header_h = 56
        self.line_h = 44
        self.pk_h = 58
        self.h = self.header_h + len(attrs) * self.line_h + self.pk_h + 12

    @property
    def box(self) -> tuple[int, int, int, int]:
        return self.x, self.y, self.x + self.w, self.y + self.h

    def anchor(self, side: str, frac: float = 0.5) -> tuple[int, int]:
        x1, y1, x2, y2 = self.box
        if side == "left":
            return x1, int(y1 + (y2 - y1) * frac)
        if side == "right":
            return x2, int(y1 + (y2 - y1) * frac)
        if side == "top":
            return int(x1 + (x2 - x1) * frac), y1
        if side == "bottom":
            return int(x1 + (x2 - x1) * frac), y2
        raise ValueError(side)


def draw_entity(draw: ImageDraw.ImageDraw, e: Entity) -> None:
    x1, y1, x2, y2 = e.box
    draw.rectangle(e.box, fill="#eeeeee", outline="#8c8c8c", width=2)
    draw.rectangle((x1, y1, x2, y1 + e.header_h), fill="#d8d8d8", outline="#8c8c8c", width=2)
    center_text(draw, (x1, y1, x2, y1 + e.header_h), e.name, F_HEADER)

    y = y1 + e.header_h + 9
    tag_x = x2 - 148
    mand_x = x2 - 62
    for attr in e.attrs:
        draw.text((x1 + 10, y), attr, font=F_ATTR, fill="#111827")
        if attr in ("编号", "标识", "订单号"):
            draw.text((tag_x, y), "<pi>", font=F_ATTR, fill="#111827")
        draw.text((mand_x, y), "<M>", font=F_ATTR, fill="#111827")
        y += e.line_h

    draw.line((x1, y + 2, x2, y + 2), fill="#8c8c8c", width=2)
    draw.rectangle((x1, y + 4, x2, y2), fill="#d5d5d5", outline=None)
    draw.text((x1 + 12, y + 14), e.pk, font=F_ATTR, fill="#111827")
    draw.text((x2 - 98, y + 14), "<pi>", font=F_ATTR, fill="#111827")


def endpoint_symbol(
    draw: ImageDraw.ImageDraw,
    pt: tuple[int, int],
    neighbor: tuple[int, int],
    card: str,
    color: str = "#647080",
) -> None:
    x, y = pt
    dx = neighbor[0] - x
    dy = neighbor[1] - y
    length = math.hypot(dx, dy) or 1
    ux, uy = dx / length, dy / length
    px, py = -uy, ux

    def xy(along: float, side: float = 0) -> tuple[int, int]:
        return int(x + ux * along + px * side), int(y + uy * along + py * side)

    circle = xy(18)
    r = 8
    draw.ellipse((circle[0] - r, circle[1] - r, circle[0] + r, circle[1] + r), fill="white", outline=color, width=2)
    if "n" in card:
        joint = xy(50)
        for tip in (xy(28, -18), xy(28, 0), xy(28, 18)):
            draw.line((*joint, *tip), fill=color, width=3)
    else:
        a = xy(42, -18)
        b = xy(42, 18)
        draw.line((*a, *b), fill=color, width=3)


def label(
    draw: ImageDraw.ImageDraw,
    x: int,
    y: int,
    text: str,
    fnt: ImageFont.ImageFont = F_REL,
    pad_x: int = 5,
    pad_y: int = 2,
) -> None:
    w, h = text_wh(draw, text, fnt)
    draw.rectangle((x - pad_x, y - pad_y, x + w + pad_x, y + h + pad_y), fill="white")
    draw.text((x, y), text, font=fnt, fill="#111827")


def point_at(pts: list[tuple[int, int]], frac: float) -> tuple[int, int]:
    lens = [math.dist(pts[i], pts[i + 1]) for i in range(len(pts) - 1)]
    total = sum(lens) or 1
    target = total * frac
    acc = 0.0
    for i, seg in enumerate(lens):
        if acc + seg >= target:
            t = (target - acc) / seg if seg else 0
            return (
                int(pts[i][0] + (pts[i + 1][0] - pts[i][0]) * t),
                int(pts[i][1] + (pts[i + 1][1] - pts[i][1]) * t),
            )
        acc += seg
    return pts[-1]


def auto_card_offset(pt: tuple[int, int], neighbor: tuple[int, int], is_end: bool) -> tuple[int, int]:
    x, y = pt
    nx, ny = neighbor
    if abs(nx - x) >= abs(ny - y):
        if nx > x:
            return (48, 10)
        return (-96, 10)
    if ny > y:
        return (12, 44)
    return (12, -60)


def polyline(
    draw: ImageDraw.ImageDraw,
    pts: list[tuple[int, int]],
    rel: str,
    c1: str,
    c2: str,
    rel_pos: float = 0.5,
    rel_offset: tuple[int, int] = (-14, -28),
    card1_offset: tuple[int, int] | None = None,
    card2_offset: tuple[int, int] | None = None,
    color: str = "#647080",
) -> None:
    for a, b in zip(pts, pts[1:]):
        draw.line((*a, *b), fill=color, width=3)
    endpoint_symbol(draw, pts[0], pts[1], c1, color)
    endpoint_symbol(draw, pts[-1], pts[-2], c2, color)

    rx, ry = point_at(pts, rel_pos)
    label(draw, rx + rel_offset[0], ry + rel_offset[1], rel)

    if card1_offset is None:
        card1_offset = auto_card_offset(pts[0], pts[1], False)
    if card2_offset is None:
        card2_offset = auto_card_offset(pts[-1], pts[-2], True)

    sx, sy = pts[0]
    ex, ey = pts[-1]
    label(draw, sx + card1_offset[0], sy + card1_offset[1], c1, F_CARD, 4, 1)
    label(draw, ex + card2_offset[0], ey + card2_offset[1], c2, F_CARD, 4, 1)


def build() -> None:
    img = Image.new("RGB", (CANVAS_W, CANVAS_H), "white")
    draw = ImageDraw.Draw(img)
    center_text(draw, (0, 28, CANVAS_W, 120), "沉浸式国风剧本杀平台 CDM 概念数据模型", F_TITLE)

    entities = {
        "creator": Entity("创作者", 80, 170, 410, ["编号", "昵称", "账号", "状态"], "创作者主标识"),
        "admin": Entity("管理员", 80, 650, 410, ["编号", "姓名", "账号", "状态"], "管理员主标识"),
        "player": Entity("玩家", 80, 1410, 410, ["编号", "昵称", "手机", "状态"], "玩家主标识"),
        "script": Entity("剧本作品", 600, 170, 430, ["编号", "标题", "题材", "世界观", "人数范围"], "剧本主标识"),
        "version": Entity("剧本版本", 1110, 170, 430, ["编号", "版本号", "发布状态", "保存时间"], "版本主标识"),
        "role": Entity("角色", 1720, 150, 430, ["编号", "名称", "角色类型", "人设摘要", "可见范围"], "角色主标识"),
        "review": Entity("发布审核", 2320, 150, 430, ["编号", "审核状态", "审核意见", "审核时间"], "审核主标识"),
        "node": Entity("剧情节点", 1720, 650, 430, ["编号", "名称", "节点类型", "阶段顺序"], "节点主标识"),
        "branch": Entity("剧情分支", 2320, 650, 430, ["编号", "名称", "触发条件", "分支状态"], "分支主标识"),
        "clue": Entity("线索", 1720, 1010, 430, ["编号", "名称", "揭示阶段", "可见规则"], "线索主标识"),
        "ticket": Entity("匹配票据", 600, 1410, 430, ["编号", "等待阶段", "匹配状态", "入队时间"], "票据主标识"),
        "group": Entity("候选成局", 1110, 1410, 430, ["编号", "成局状态", "创建时间"], "成局主标识"),
        "room": Entity("游戏房间", 1720, 1410, 430, ["编号", "房间编码", "房间状态", "开局时间"], "房间主标识"),
        "member": Entity("房间成员", 2320, 1410, 430, ["编号", "座位号", "准备状态"], "成员主标识"),
        "session": Entity("剧情会话", 1720, 1810, 430, ["编号", "当前阶段", "当前轮次", "会话状态"], "会话主标识"),
        "snapshot": Entity("阶段快照", 600, 2260, 430, ["编号", "阶段编码", "快照版本"], "快照主标识"),
        "clue_state": Entity("线索状态", 1110, 2260, 430, ["编号", "线索状态", "可见范围"], "线索状态主标识"),
        "event": Entity("事件记录", 1720, 2260, 430, ["编号", "事件类型", "发言方", "事件摘要"], "事件主标识"),
        "settlement": Entity("结算结果", 2320, 2260, 430, ["编号", "结局类型", "结果摘要", "结算时间"], "结算主标识"),
    }

    for e in entities.values():
        draw_entity(draw, e)

    e = entities
    polyline(draw, [e["creator"].anchor("right"), e["script"].anchor("left")], "创作", "1", "0,n")
    polyline(draw, [e["script"].anchor("right"), e["version"].anchor("left")], "拥有", "1", "1,n")
    polyline(draw, [e["version"].anchor("right", 0.28), e["role"].anchor("left", 0.55)], "定义", "1", "0,n")
    polyline(
        draw,
        [e["version"].anchor("right", 0.52), (1650, 350), (1650, 800), e["node"].anchor("left", 0.50)],
        "编排",
        "1",
        "0,n",
        0.63,
        (-28, -18),
    )
    polyline(
        draw,
        [e["version"].anchor("right", 0.76), (1630, 420), (1630, 1180), e["clue"].anchor("left", 0.55)],
        "配置",
        "1",
        "0,n",
        0.62,
        (-28, -18),
    )
    polyline(draw, [e["node"].anchor("right", 0.50), e["branch"].anchor("left", 0.50)], "触发", "1", "0,n")
    polyline(
        draw,
        [e["node"].anchor("bottom", 0.50), e["clue"].anchor("top", 0.50)],
        "揭示",
        "1",
        "0,n",
        0.50,
        (14, -12),
        (12, 10),
        (12, -28),
    )
    polyline(
        draw,
        [e["version"].anchor("top", 0.55), (1345, 130), (2535, 130), e["review"].anchor("top", 0.50)],
        "提交",
        "1",
        "0,n",
        0.55,
        (-16, 8),
        (12, -28),
        (12, -28),
    )
    polyline(
        draw,
        [e["admin"].anchor("right", 0.48), (540, 795), (540, 570), (2535, 570), e["review"].anchor("bottom", 0.50)],
        "审核",
        "1",
        "0,n",
        0.55,
        (-14, -26),
        (14, 8),
        (12, 10),
    )

    polyline(draw, [e["player"].anchor("right"), e["ticket"].anchor("left")], "发起", "1", "0,n")
    polyline(
        draw,
        [e["ticket"].anchor("top", 0.50), (815, 1360), (815, e["script"].anchor("bottom", 0.50)[1]), e["script"].anchor("bottom", 0.50)],
        "选择",
        "0,n",
        "1",
        0.42,
        (-16, -25),
        (12, -28),
        (12, 10),
    )
    polyline(draw, [e["ticket"].anchor("right"), e["group"].anchor("left")], "组成", "1,n", "1")
    polyline(draw, [e["group"].anchor("right"), e["room"].anchor("left")], "生成", "1", "1")
    polyline(draw, [e["room"].anchor("right"), e["member"].anchor("left")], "包含", "1", "1,n")
    polyline(
        draw,
        [e["version"].anchor("bottom", 0.50), (1325, 560), (1650, 560), (1650, 1360), (1935, 1360), e["room"].anchor("top", 0.50)],
        "基于",
        "1",
        "0,n",
        0.55,
        (-16, -25),
        (12, 10),
        (12, -28),
    )
    polyline(
        draw,
        [e["member"].anchor("top", 0.50), (2535, 1360), (2820, 1360), (2820, 120), (1935, 120), e["role"].anchor("top", 0.50)],
        "分配",
        "0,n",
        "1",
        0.52,
        (-14, 8),
        (12, -28),
        (12, -28),
    )

    polyline(
        draw,
        [e["room"].anchor("bottom", 0.50), e["session"].anchor("top", 0.50)],
        "开启",
        "1",
        "1",
        0.50,
        (14, -12),
        (12, 10),
        (12, -28),
    )
    polyline(
        draw,
        [e["session"].anchor("bottom", 0.15), (1784, 2190), (815, 2190), e["snapshot"].anchor("top", 0.50)],
        "产生",
        "1",
        "0,n",
        0.55,
        (-16, -25),
        (12, 10),
        (12, -28),
    )
    polyline(
        draw,
        [e["session"].anchor("bottom", 0.42), (1900, 2210), (1325, 2210), e["clue_state"].anchor("top", 0.50)],
        "维护",
        "1",
        "0,n",
        0.48,
        (-16, -25),
        (12, 10),
        (12, -28),
    )
    polyline(
        draw,
        [e["session"].anchor("bottom", 0.68), e["event"].anchor("top", 0.50)],
        "记录",
        "1",
        "0,n",
        0.48,
        (14, -12),
        (12, 10),
        (12, -28),
    )
    polyline(
        draw,
        [e["session"].anchor("right", 0.65), (2260, 1980), (2260, 2210), (2535, 2210), e["settlement"].anchor("top", 0.50)],
        "形成",
        "1",
        "0,1",
        0.52,
        (-14, -26),
        (14, 8),
        (12, -28),
    )

    OUT.parent.mkdir(parents=True, exist_ok=True)
    img.save(OUT, "PNG", optimize=True)
    print(OUT)


if __name__ == "__main__":
    build()
