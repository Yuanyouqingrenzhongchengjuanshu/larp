from __future__ import annotations

import math
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont


ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "output" / "doc" / "revision-assets" / "figure-cdm-concept-model.png"
FONT_REGULAR = Path("C:/Windows/Fonts/msyh.ttc")
FONT_BOLD = Path("C:/Windows/Fonts/msyhbd.ttc")


def font(size: int, bold: bool = False) -> ImageFont.FreeTypeFont:
    path = FONT_BOLD if bold and FONT_BOLD.exists() else FONT_REGULAR
    if path.exists():
        return ImageFont.truetype(str(path), size=size)
    return ImageFont.load_default()


def text_size(draw: ImageDraw.ImageDraw, text: str, fnt: ImageFont.ImageFont) -> tuple[int, int]:
    box = draw.multiline_textbbox((0, 0), text, font=fnt, spacing=8, align="center")
    return box[2] - box[0], box[3] - box[1]


def wrap_text(draw: ImageDraw.ImageDraw, text: str, fnt: ImageFont.ImageFont, max_width: int) -> str:
    lines: list[str] = []
    for paragraph in text.split("\n"):
        current = ""
        for ch in paragraph:
            candidate = current + ch
            if text_size(draw, candidate, fnt)[0] <= max_width or not current:
                current = candidate
            else:
                lines.append(current)
                current = ch
        if current:
            lines.append(current)
    return "\n".join(lines)


def centered_text(
    draw: ImageDraw.ImageDraw,
    box: tuple[int, int, int, int],
    text: str,
    fnt: ImageFont.ImageFont,
    fill: str = "#0f172a",
) -> None:
    x1, y1, x2, y2 = box
    wrapped = wrap_text(draw, text, fnt, x2 - x1 - 34)
    w, h = text_size(draw, wrapped, fnt)
    draw.multiline_text(
        (x1 + (x2 - x1 - w) / 2, y1 + (y2 - y1 - h) / 2),
        wrapped,
        font=fnt,
        fill=fill,
        spacing=8,
        align="center",
    )


def box(
    draw: ImageDraw.ImageDraw,
    xy: tuple[int, int, int, int],
    text: str,
    fill: str,
    stroke: str,
    fnt: ImageFont.ImageFont,
    radius: int = 0,
    width: int = 3,
) -> None:
    if radius:
        draw.rounded_rectangle(xy, radius=radius, fill=fill, outline=stroke, width=width)
    else:
        draw.rectangle(xy, fill=fill, outline=stroke, width=width)
    centered_text(draw, xy, text, fnt)


def domain(draw: ImageDraw.ImageDraw, xy: tuple[int, int, int, int], title: str) -> None:
    x1, y1, x2, y2 = xy
    draw.rectangle(xy, fill="#f8fafc", outline="#94a3b8", width=3)
    draw.rectangle((x1, y1, x2, y1 + 58), fill="#f1f5f9", outline="#94a3b8", width=3)
    centered_text(draw, (x1, y1, x2, y1 + 58), title, font(30, True), "#1e293b")


def edge_label(draw: ImageDraw.ImageDraw, point: tuple[int, int], text: str) -> None:
    fnt = font(22)
    w, h = text_size(draw, text, fnt)
    x, y = point
    pad_x, pad_y = 10, 5
    draw.rectangle((x - w / 2 - pad_x, y - h / 2 - pad_y, x + w / 2 + pad_x, y + h / 2 + pad_y), fill="white")
    draw.text((x - w / 2, y - h / 2), text, font=fnt, fill="#0f172a")


def arrow_head(draw: ImageDraw.ImageDraw, start: tuple[int, int], end: tuple[int, int], color: str = "#334155") -> None:
    x1, y1 = start
    x2, y2 = end
    dx, dy = x2 - x1, y2 - y1
    length = math.hypot(dx, dy) or 1
    ux, uy = dx / length, dy / length
    px, py = -uy, ux
    size = 18
    left = (x2 - ux * size + px * size * 0.55, y2 - uy * size + py * size * 0.55)
    right = (x2 - ux * size - px * size * 0.55, y2 - uy * size - py * size * 0.55)
    draw.polygon([(x2, y2), left, right], fill=color)


def arrow(
    draw: ImageDraw.ImageDraw,
    points: list[tuple[int, int]],
    label: str | None = None,
    label_at: float = 0.5,
    color: str = "#334155",
    dashed: bool = False,
) -> None:
    width = 4
    for a, b in zip(points, points[1:]):
        if dashed:
            x1, y1 = a
            x2, y2 = b
            segments = 18
            for i in range(segments):
                if i % 2 == 0:
                    p1 = (x1 + (x2 - x1) * i / segments, y1 + (y2 - y1) * i / segments)
                    p2 = (x1 + (x2 - x1) * (i + 1) / segments, y1 + (y2 - y1) * (i + 1) / segments)
                    draw.line((*p1, *p2), fill=color, width=width)
        else:
            draw.line((*a, *b), fill=color, width=width)
    arrow_head(draw, points[-2], points[-1], color)
    if label:
        lengths = [math.hypot(points[i + 1][0] - points[i][0], points[i + 1][1] - points[i][1]) for i in range(len(points) - 1)]
        total = sum(lengths) or 1
        target = total * label_at
        acc = 0
        for i, seg_len in enumerate(lengths):
            if acc + seg_len >= target:
                t = (target - acc) / seg_len if seg_len else 0
                x = int(points[i][0] + (points[i + 1][0] - points[i][0]) * t)
                y = int(points[i][1] + (points[i + 1][1] - points[i][1]) * t)
                edge_label(draw, (x, y), label)
                break
            acc += seg_len


def center_right(xy: tuple[int, int, int, int]) -> tuple[int, int]:
    return xy[2], (xy[1] + xy[3]) // 2


def center_left(xy: tuple[int, int, int, int]) -> tuple[int, int]:
    return xy[0], (xy[1] + xy[3]) // 2


def top_center(xy: tuple[int, int, int, int]) -> tuple[int, int]:
    return (xy[0] + xy[2]) // 2, xy[1]


def bottom_center(xy: tuple[int, int, int, int]) -> tuple[int, int]:
    return (xy[0] + xy[2]) // 2, xy[3]


def main() -> None:
    image = Image.new("RGB", (2800, 1900), "white")
    draw = ImageDraw.Draw(image)

    draw.text((1120, 42), "CDM 概念数据模型", font=font(50, True), fill="#0f172a")
    domain(draw, (60, 140, 2740, 740), "创作定义域")
    domain(draw, (60, 800, 2740, 1140), "匹配开局域")
    domain(draw, (60, 1200, 2740, 1715), "局内运行域")

    f_entity = font(28, True)
    f_actor = font(28, True)
    actor_fill, actor_stroke = "#e0f2fe", "#0284c7"
    author_fill, author_stroke = "#dcfce7", "#16a34a"
    runtime_fill, runtime_stroke = "#ede9fe", "#7c3aed"

    nodes = {
        "creator": (100, 265, 340, 365),
        "admin": (450, 545, 690, 640),
        "player": (100, 920, 340, 1020),
        "script": (450, 265, 690, 365),
        "version": (780, 265, 1020, 365),
        "role": (1120, 225, 1360, 315),
        "node": (1120, 355, 1360, 445),
        "clue": (1120, 485, 1360, 575),
        "branch": (1480, 355, 1720, 445),
        "review": (780, 545, 1020, 640),
        "ticket": (450, 920, 690, 1020),
        "group": (730, 920, 970, 1020),
        "room": (1010, 920, 1270, 1020),
        "member": (1450, 920, 1710, 1020),
        "session": (780, 1305, 1040, 1405),
        "snapshot": (450, 1510, 690, 1605),
        "clue_state": (800, 1510, 1040, 1605),
        "event": (1150, 1510, 1390, 1605),
        "settlement": (1500, 1510, 1740, 1605),
    }

    box(draw, nodes["creator"], "创作者", actor_fill, actor_stroke, f_actor, radius=8)
    box(draw, nodes["admin"], "管理员", actor_fill, actor_stroke, f_actor, radius=8)
    box(draw, nodes["player"], "玩家", actor_fill, actor_stroke, f_actor, radius=8)
    for key, text in [
        ("script", "剧本作品"),
        ("version", "剧本版本"),
        ("role", "角色"),
        ("node", "剧情节点"),
        ("clue", "线索"),
        ("branch", "剧情分支"),
        ("review", "发布审核"),
    ]:
        box(draw, nodes[key], text, author_fill, author_stroke, f_entity)

    for key, text in [
        ("ticket", "匹配票据"),
        ("group", "候选成局"),
        ("room", "游戏房间\n绑定剧本版本"),
        ("member", "房间成员\n分配角色"),
        ("session", "剧情会话\n由房间开启"),
        ("snapshot", "阶段快照\n对应剧情节点"),
        ("clue_state", "线索状态\n对应线索"),
        ("event", "事件记录"),
        ("settlement", "结算结果"),
    ]:
        box(draw, nodes[key], text, runtime_fill, runtime_stroke, f_entity)

    # 创作定义域
    arrow(draw, [center_right(nodes["creator"]), center_left(nodes["script"])], "1 创建 N")
    arrow(draw, [center_right(nodes["script"]), center_left(nodes["version"])], "1 拥有 N")
    arrow(draw, [center_right(nodes["version"]), (1235, 270), center_left(nodes["role"])], "1 定义 N")
    arrow(draw, [center_right(nodes["version"]), center_left(nodes["node"])], "1 编排 N")
    arrow(draw, [center_right(nodes["version"]), (1235, 515), center_left(nodes["clue"])], "1 配置 N")
    arrow(draw, [center_right(nodes["node"]), center_left(nodes["branch"])], "1 触发 N")
    arrow(draw, [bottom_center(nodes["node"]), top_center(nodes["clue"])], "1 揭示 N")
    arrow(draw, [bottom_center(nodes["version"]), top_center(nodes["review"])], "1 提交 N")
    arrow(draw, [center_right(nodes["admin"]), center_left(nodes["review"])], "1 审核 N")

    # 匹配开局域
    arrow(draw, [center_right(nodes["player"]), center_left(nodes["ticket"])], "1 发起 N")
    arrow(draw, [center_right(nodes["ticket"]), center_left(nodes["group"])], "N 组成 1")
    arrow(draw, [center_right(nodes["group"]), center_left(nodes["room"])], "1 生成 1")
    arrow(draw, [center_right(nodes["room"]), center_left(nodes["member"])], "1 包含 N")

    # 局内运行域
    arrow(draw, [bottom_center(nodes["session"]), (910, 1455), top_center(nodes["snapshot"])], "1 产生 N", 0.62)
    arrow(draw, [bottom_center(nodes["session"]), top_center(nodes["clue_state"])], "1 维护 N")
    arrow(draw, [bottom_center(nodes["session"]), (910, 1455), top_center(nodes["event"])], "1 记录 N", 0.62)
    arrow(draw, [center_right(nodes["session"]), (1670, 1355), center_left(nodes["settlement"])], "1 形成 1")

    note = "说明：CDM 只表达业务概念实体、实体关系和基数，不展示字段类型、数据库名或物理表结构。"
    centered_text(draw, (460, 1760, 2340, 1815), note, font(26), "#334155")

    OUT.parent.mkdir(parents=True, exist_ok=True)
    image.save(OUT, "PNG", optimize=True)
    print(OUT)


if __name__ == "__main__":
    main()
