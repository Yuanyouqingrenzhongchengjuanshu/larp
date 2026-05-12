from __future__ import annotations

import shutil
from io import BytesIO
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile
from xml.etree import ElementTree as ET

from docx import Document
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.shared import Inches
from docx.text.paragraph import Paragraph
from docx.oxml import OxmlElement
from PIL import Image, ImageDraw, ImageFont


ROOT = Path(__file__).resolve().parents[1]
DOCX_PATH = ROOT / "output" / "doc" / "2026-毕业论文-按批注修订稿.docx"
ASSET_DIR = ROOT / "output" / "doc" / "revision-assets"
TMP_DIR = ROOT / "tmp" / "docs"

FONT_REGULAR = Path("C:/Windows/Fonts/msyh.ttc")
FONT_BOLD = Path("C:/Windows/Fonts/msyhbd.ttc")

W_NS = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
A_NS = "http://schemas.openxmlformats.org/drawingml/2006/main"
R_NS = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
REL_NS = "http://schemas.openxmlformats.org/package/2006/relationships"
CT_NS = "http://schemas.openxmlformats.org/package/2006/content-types"

ET.register_namespace("w", W_NS)
ET.register_namespace("a", A_NS)
ET.register_namespace("r", R_NS)
ET.register_namespace("", REL_NS)


def font(size: int, bold: bool = False) -> ImageFont.FreeTypeFont:
    path = FONT_BOLD if bold and FONT_BOLD.exists() else FONT_REGULAR
    if path.exists():
        return ImageFont.truetype(str(path), size=size)
    return ImageFont.load_default()


def text_size(draw: ImageDraw.ImageDraw, text: str, fnt: ImageFont.ImageFont) -> tuple[int, int]:
    box = draw.multiline_textbbox((0, 0), text, font=fnt, spacing=6, align="center")
    return box[2] - box[0], box[3] - box[1]


def wrap_text(draw: ImageDraw.ImageDraw, text: str, fnt: ImageFont.ImageFont, max_width: int) -> str:
    if "\n" in text:
        parts = []
        for part in text.split("\n"):
            parts.extend(wrap_text(draw, part, fnt, max_width).split("\n"))
        return "\n".join(parts)

    lines: list[str] = []
    current = ""
    for ch in text:
        candidate = current + ch
        if text_size(draw, candidate, fnt)[0] <= max_width or not current:
            current = candidate
        else:
            lines.append(current)
            current = ch
    if current:
        lines.append(current)
    return "\n".join(lines)


def draw_centered_text(
    draw: ImageDraw.ImageDraw,
    box: tuple[int, int, int, int],
    text: str,
    fnt: ImageFont.ImageFont,
    fill: str = "#0f172a",
    max_width_pad: int = 18,
) -> None:
    x1, y1, x2, y2 = box
    wrapped = wrap_text(draw, text, fnt, x2 - x1 - max_width_pad * 2)
    w, h = text_size(draw, wrapped, fnt)
    draw.multiline_text(
        (x1 + (x2 - x1 - w) / 2, y1 + (y2 - y1 - h) / 2),
        wrapped,
        font=fnt,
        fill=fill,
        spacing=6,
        align="center",
    )


def draw_box(
    draw: ImageDraw.ImageDraw,
    box: tuple[int, int, int, int],
    text: str,
    fill: str = "#eaf2ff",
    outline: str = "#4b78ad",
    width: int = 2,
    fnt: ImageFont.ImageFont | None = None,
) -> None:
    draw.rounded_rectangle(box, radius=0, fill=fill, outline=outline, width=width)
    draw_centered_text(draw, box, text, fnt or font(22), max_width_pad=14)


def draw_ellipse(
    draw: ImageDraw.ImageDraw,
    box: tuple[int, int, int, int],
    text: str,
    fill: str = "#eaf2ff",
    outline: str = "#4b78ad",
    width: int = 2,
    fnt: ImageFont.ImageFont | None = None,
) -> None:
    draw.ellipse(box, fill=fill, outline=outline, width=width)
    draw_centered_text(draw, box, text, fnt or font(22), max_width_pad=22)


def draw_arrow(
    draw: ImageDraw.ImageDraw,
    start: tuple[int, int],
    end: tuple[int, int],
    fill: str = "#4b5563",
    width: int = 2,
    dashed: bool = False,
) -> None:
    if dashed:
        x1, y1 = start
        x2, y2 = end
        steps = 16
        for i in range(steps):
            if i % 2 == 0:
                sx = x1 + (x2 - x1) * i / steps
                sy = y1 + (y2 - y1) * i / steps
                ex = x1 + (x2 - x1) * (i + 1) / steps
                ey = y1 + (y2 - y1) * (i + 1) / steps
                draw.line((sx, sy, ex, ey), fill=fill, width=width)
    else:
        draw.line((*start, *end), fill=fill, width=width)
    x1, y1 = start
    x2, y2 = end
    dx, dy = x2 - x1, y2 - y1
    length = max((dx * dx + dy * dy) ** 0.5, 1)
    ux, uy = dx / length, dy / length
    px, py = -uy, ux
    size = 12
    tip = (x2, y2)
    left = (x2 - ux * size + px * size * 0.55, y2 - uy * size + py * size * 0.55)
    right = (x2 - ux * size - px * size * 0.55, y2 - uy * size - py * size * 0.55)
    draw.polygon([tip, left, right], fill=fill)


def create_canvas(size: tuple[int, int]) -> tuple[Image.Image, ImageDraw.ImageDraw]:
    image = Image.new("RGB", size, "white")
    return image, ImageDraw.Draw(image)


def generate_usecase(path: Path) -> None:
    image, draw = create_canvas((1100, 760))
    draw.text((430, 26), "系统核心用例图", font=font(30, True), fill="#0f172a")
    actor_f = font(22)
    use_f = font(20)

    creator = (60, 118, 180, 180)
    player = (60, 520, 180, 582)
    admin = (914, 240, 1034, 302)
    draw_box(draw, creator, "创作者", "#fff7ed", "#f59e0b", fnt=actor_f)
    draw_box(draw, player, "玩家", "#fff7ed", "#f59e0b", fnt=actor_f)
    draw_box(draw, admin, "管理员", "#fff7ed", "#f59e0b", fnt=actor_f)

    creator_cases = [
        ("创建剧本", (300, 96, 470, 150)),
        ("编辑角色", (300, 170, 470, 224)),
        ("编排剧情", (300, 244, 470, 298)),
        ("定义线索", (300, 318, 470, 372)),
        ("AI 可玩性评估", (300, 392, 470, 446)),
        ("提交发布", (300, 466, 470, 520)),
    ]
    for label, box in creator_cases:
        draw_ellipse(draw, box, label, fnt=use_f)
        draw_arrow(draw, (180, 149), (box[0], (box[1] + box[3]) // 2), width=2)

    review = (640, 458, 810, 512)
    draw_ellipse(draw, review, "发布审核", fnt=use_f)
    draw_arrow(draw, (470, 493), (640, 485), dashed=True, width=2)
    draw.text((532, 451), "<<include>>", font=font(18), fill="#111827")

    admin_cases = [
        ("审核决策", (640, 198, 810, 252)),
        ("风险事件查看", (640, 278, 810, 332)),
        ("会话详情查询", (640, 358, 810, 412)),
    ]
    for label, box in admin_cases:
        draw_ellipse(draw, box, label, fnt=use_f)
        draw_arrow(draw, (914, 271), (box[2], (box[1] + box[3]) // 2), width=2)
    draw_arrow(draw, (914, 271), (810, 485), width=2)

    player_cases = [
        ("浏览剧本", (300, 548, 470, 602)),
        ("发起匹配", (300, 622, 470, 676)),
        ("局内互动", (640, 548, 810, 602)),
        ("查看结算", (640, 622, 810, 676)),
        ("AI NPC 回复", (864, 548, 1034, 602)),
        ("TTS / Three.js\n增强", (850, 622, 1060, 684)),
    ]
    for label, box in player_cases[:2]:
        draw_ellipse(draw, box, label, fnt=use_f)
        draw_arrow(draw, (180, 551), (box[0], (box[1] + box[3]) // 2), width=2)
    for label, box in player_cases[2:]:
        draw_ellipse(draw, box, label, fnt=use_f)
    draw_arrow(draw, (470, 649), (640, 575), width=2)
    draw_arrow(draw, (470, 649), (640, 649), width=2)
    draw_arrow(draw, (810, 575), (864, 575), width=2)
    draw_arrow(draw, (810, 575), (864, 649), width=2)
    image.save(path)


def generate_module_interaction(path: Path) -> None:
    image, draw = create_canvas((1300, 760))
    draw.text((520, 26), "系统模块交互图", font=font(30, True), fill="#0f172a")
    f = font(20)
    boxes = {
        "creator": (70, 110, 310, 188, "创作者模块\n剧本 / 角色\n剧情 / 线索", "#eaf2ff", "#4b78ad"),
        "player": (70, 302, 310, 380, "玩家模块\n匹配 / 会话 / 结算", "#eaf2ff", "#4b78ad"),
        "admin": (70, 520, 310, 598, "管理模块\n审核 / 风险 / 会话详情", "#eaf2ff", "#4b78ad"),
        "server": (500, 142, 780, 226, "Spring Boot 业务服务\n结构化业务状态", "#ecfdf5", "#16a34a"),
        "ai": (500, 332, 780, 416, "FastAPI AI 服务\n创作辅助 / NPC / 校验", "#f5f3ff", "#7c3aed"),
        "test": (500, 548, 780, 632, "测试证据模块\n自动化 / 浏览器 / 采样", "#fffbeb", "#d97706"),
        "mysql": (960, 114, 1220, 190, "MySQL\n创作与会话事实", "#fff1f2", "#ef4444"),
        "redis": (960, 294, 1220, 370, "Redis\n匹配队列 / 热上下文", "#fff1f2", "#ef4444"),
        "rag": (930, 404, 1246, 512, "向量检索适配层\n本地 RAG\nMilvus adapter", "#fff1f2", "#ef4444"),
        "scene": (960, 568, 1220, 644, "Three.js / TTS\n沉浸增强展示", "#fff1f2", "#ef4444"),
    }
    for _, (x1, y1, x2, y2, label, fill, outline) in boxes.items():
        draw_box(draw, (x1, y1, x2, y2), label, fill, outline, fnt=f)
    arrows = [
        ("creator", "server"),
        ("player", "server"),
        ("admin", "server"),
        ("server", "mysql"),
        ("server", "ai"),
        ("ai", "redis"),
        ("ai", "rag"),
        ("player", "scene"),
        ("test", "scene"),
    ]
    for start_key, end_key in arrows:
        s = boxes[start_key]
        e = boxes[end_key]
        start = (s[2], (s[1] + s[3]) // 2)
        end = (e[0], (e[1] + e[3]) // 2)
        if start_key == "server" and end_key == "ai":
            start = ((s[0] + s[2]) // 2, s[3])
            end = ((e[0] + e[2]) // 2, e[1])
        draw_arrow(draw, start, end)
    image.save(path)


def generate_activity(path: Path) -> None:
    image, draw = create_canvas((760, 990))
    draw.text((230, 26), "创作者主流程活动图", font=font(30, True), fill="#0f172a")
    f = font(22)
    cx = 380
    steps = [
        ("填写剧本主档", 118),
        ("进入版本工作台", 218),
        ("维护角色 / 剧情 / 线索", 318),
        ("执行 AI 可玩性评估", 418),
    ]
    draw.ellipse((cx - 18, 82, cx + 18, 118), fill="#111827")
    last_y = 118
    for label, y in steps:
        box = (220, y, 540, y + 62)
        draw_box(draw, box, label, "#ecfdf5", "#43a047", fnt=f)
        draw_arrow(draw, (cx, last_y), (cx, y), width=2)
        last_y = y + 62

    decision = [(cx, 542), (490, 608), (cx, 674), (270, 608)]
    draw.polygon(decision, fill="#fff4cf", outline="#f59e0b")
    draw_centered_text(draw, (296, 570, 464, 646), "评估是否通过", f, max_width_pad=8)
    draw_arrow(draw, (cx, last_y), (cx, 542), width=2)

    draw_box(draw, (220, 724, 540, 786), "提交发布申请", "#ecfdf5", "#43a047", fnt=f)
    draw_box(draw, (220, 826, 540, 888), "发布为可匹配剧本", "#ecfdf5", "#43a047", fnt=f)
    draw_arrow(draw, (cx, 674), (cx, 724), width=2)
    draw.text((398, 685), "是", font=font(18), fill="#111827")
    draw_arrow(draw, (cx, 786), (cx, 826), width=2)

    draw.line((490, 608, 642, 608, 642, 349, 540, 349), fill="#4b5563", width=2)
    draw_arrow(draw, (642, 349), (540, 349), width=2)
    draw.text((512, 574), "否", font=font(18), fill="#111827")
    draw_arrow(draw, (cx, 888), (cx, 922), width=2)
    draw.ellipse((cx - 24, 922, cx + 24, 970), outline="#111827", width=4)
    draw.ellipse((cx - 12, 934, cx + 12, 958), fill="#111827")
    image.save(path)


def generate_cdm(path: Path) -> None:
    image, draw = create_canvas((1200, 720))
    draw.text((438, 28), "CDM 概念数据模型", font=font(30, True), fill="#0f172a")
    f = font(21)
    boxes = {
        "script": (70, 110, 230, 170, "剧本主档"),
        "version": (310, 110, 470, 170, "剧本版本"),
        "role": (620, 70, 780, 130, "角色"),
        "node": (620, 170, 780, 230, "剧情节点"),
        "branch": (620, 270, 780, 330, "剧情分支"),
        "clue": (620, 370, 780, 430, "线索"),
        "ticket": (70, 470, 230, 530, "匹配票据"),
        "room": (310, 470, 470, 530, "房间"),
        "room_player": (620, 470, 780, 530, "房间玩家"),
        "session": (310, 590, 470, 650, "剧情会话"),
        "clue_state": (620, 590, 780, 650, "线索状态"),
        "event": (830, 590, 990, 650, "时间线事件"),
        "settlement": (1020, 590, 1180, 650, "结算结果"),
    }
    for key, box in boxes.items():
        coords = box[:4]
        label = box[4]
        fill = "#eaf2ff" if key in {"script", "version", "role", "node", "branch", "clue"} else "#ecfdf5"
        if key in {"session", "clue_state", "event", "settlement"}:
            fill = "#fffbeb"
        draw_box(draw, coords, label, fill, "#4b78ad" if fill == "#eaf2ff" else "#16a34a", fnt=f)
    for s, e in [
        ("script", "version"),
        ("version", "role"),
        ("version", "node"),
        ("version", "branch"),
        ("version", "clue"),
        ("ticket", "room"),
        ("room", "version"),
        ("room", "room_player"),
        ("room", "session"),
        ("session", "clue_state"),
        ("session", "event"),
        ("session", "settlement"),
    ]:
        sb, eb = boxes[s][:4], boxes[e][:4]
        draw_arrow(draw, (sb[2], (sb[1] + sb[3]) // 2), (eb[0], (eb[1] + eb[3]) // 2))
    image.save(path)


def draw_table_entity(
    draw: ImageDraw.ImageDraw,
    box: tuple[int, int, int, int],
    name: str,
    fields: list[str],
    header_fill: str,
) -> None:
    x1, y1, x2, y2 = box
    draw.rectangle(box, fill="white", outline="#374151", width=2)
    draw.rectangle((x1, y1, x2, y1 + 34), fill=header_fill, outline="#374151", width=2)
    draw_centered_text(draw, (x1, y1, x2, y1 + 34), name, font(18), max_width_pad=8)
    y = y1 + 42
    for field in fields:
        draw.text((x1 + 8, y), field, font=font(14), fill="#111827")
        y += 24


def generate_pdm(path: Path) -> None:
    image, draw = create_canvas((1700, 1040))
    draw.text((690, 26), "PDM 物理数据模型", font=font(30, True), fill="#0f172a")
    blue = "#eaf2ff"
    green = "#ecfdf5"
    yellow = "#fffbeb"
    entities = {
        "larp_script": ((50, 100, 300, 244), blue, ["script_id BIGINT PK", "title VARCHAR(128)", "world_type VARCHAR(64)", "player_count_min INT"]),
        "script_version": ((370, 100, 640, 268), blue, ["version_id BIGINT PK", "script_id BIGINT FK", "version_no VARCHAR(32)", "release_status TINYINT", "content_snapshot JSON"]),
        "script_role": ((720, 80, 990, 248), blue, ["role_id VARCHAR(64) PK", "version_id BIGINT FK", "role_type VARCHAR(32)", "role_name VARCHAR(64)", "private_setting TEXT"]),
        "plot_node": ((720, 286, 990, 454), blue, ["node_id VARCHAR(64) PK", "version_id BIGINT FK", "node_type VARCHAR(32)", "stage_order INT", "summary TEXT"]),
        "plot_branch_clue": ((720, 492, 990, 684), blue, ["id VARCHAR(64) PK", "version_id BIGINT FK", "from_node_id VARCHAR(64)", "to_node_id VARCHAR(64)", "trigger_rule TEXT", "visibility_rule TEXT"]),
        "match_ticket": ((50, 520, 320, 688), green, ["ticket_id BIGINT PK", "script_id BIGINT FK", "user_id BIGINT", "status VARCHAR(32)", "max_wait_seconds INT"]),
        "game_room": ((390, 520, 660, 688), green, ["room_id BIGINT PK", "script_id BIGINT FK", "version_id BIGINT FK", "room_status VARCHAR(32)", "player_count INT"]),
        "room_player": ((390, 760, 660, 928), green, ["id BIGINT PK", "room_id BIGINT FK", "user_id BIGINT", "role_id VARCHAR(64)", "seat_no INT"]),
        "plot_session": ((1090, 230, 1360, 422), yellow, ["session_id BIGINT PK", "room_id BIGINT FK", "version_id BIGINT FK", "current_stage_id VARCHAR(64)", "status VARCHAR(32)", "stage_snapshot JSON"]),
        "session_clue_state": ((1440, 150, 1680, 318), yellow, ["id BIGINT PK", "session_id BIGINT FK", "clue_id VARCHAR(64)", "reveal_status VARCHAR(32)", "holder_user_id BIGINT"]),
        "session_event_log": ((1440, 410, 1680, 578), yellow, ["event_id BIGINT PK", "session_id BIGINT FK", "actor_user_id BIGINT", "event_type VARCHAR(32)", "payload JSON"]),
        "session_settlement": ((1440, 690, 1680, 858), yellow, ["settlement_id BIGINT PK", "session_id BIGINT FK", "ending_type VARCHAR(64)", "winner_side VARCHAR(64)", "result_json JSON"]),
    }
    centers = {}
    for name, (box, fill, fields) in entities.items():
        draw_table_entity(draw, box, name, fields, fill)
        centers[name] = ((box[0] + box[2]) // 2, (box[1] + box[3]) // 2)
    def edge(a: str, b: str) -> None:
        ab = entities[a][0]
        bb = entities[b][0]
        if bb[0] >= ab[2]:
            start = (ab[2], (ab[1] + ab[3]) // 2)
            end = (bb[0], (bb[1] + bb[3]) // 2)
        elif bb[2] <= ab[0]:
            start = (ab[0], (ab[1] + ab[3]) // 2)
            end = (bb[2], (bb[1] + bb[3]) // 2)
        elif bb[1] >= ab[3]:
            start = ((ab[0] + ab[2]) // 2, ab[3])
            end = ((bb[0] + bb[2]) // 2, bb[1])
        else:
            start = ((ab[0] + ab[2]) // 2, ab[1])
            end = ((bb[0] + bb[2]) // 2, bb[3])
        draw_arrow(draw, start, end, width=2)
    for a, b in [
        ("larp_script", "script_version"),
        ("script_version", "script_role"),
        ("script_version", "plot_node"),
        ("match_ticket", "game_room"),
        ("game_room", "room_player"),
        ("plot_session", "session_clue_state"),
        ("plot_session", "session_event_log"),
        ("plot_session", "session_settlement"),
    ]:
        edge(a, b)
    version_box = entities["script_version"][0]
    branch_box = entities["plot_branch_clue"][0]
    branch_route = [
        (version_box[2], (version_box[1] + version_box[3]) // 2),
        (690, (version_box[1] + version_box[3]) // 2),
        (690, branch_box[1] + 28),
    ]
    draw.line(branch_route, fill="#4b5563", width=2)
    draw_arrow(draw, branch_route[-1], (branch_box[0], branch_box[1] + 28), width=2)
    room_box = entities["game_room"][0]
    session_box = entities["plot_session"][0]
    route = [
        (room_box[2], (room_box[1] + room_box[3]) // 2),
        (690, (room_box[1] + room_box[3]) // 2),
        (690, 958),
        (1060, 958),
        (1060, (session_box[1] + session_box[3]) // 2),
    ]
    draw.line(route, fill="#4b5563", width=2)
    draw_arrow(draw, route[-1], (session_box[0], (session_box[1] + session_box[3]) // 2), width=2)
    image.save(path)


def insert_paragraph_after(paragraph: Paragraph) -> Paragraph:
    new_p = OxmlElement("w:p")
    paragraph._p.addnext(new_p)
    return Paragraph(new_p, paragraph._parent)


def set_paragraph_text(paragraph: Paragraph, text: str) -> None:
    for run in paragraph.runs:
        run.text = ""
    if paragraph.runs:
        paragraph.runs[0].text = text
    else:
        paragraph.add_run(text)


def find_paragraph(doc: Document, prefix: str) -> Paragraph:
    for paragraph in doc.paragraphs:
        if paragraph.text.strip().startswith(prefix):
            return paragraph
    raise ValueError(f"paragraph not found: {prefix}")


def caption_style(doc: Document):
    for paragraph in doc.paragraphs:
        if paragraph.text.strip().startswith("图4-1"):
            return paragraph.style
    return None


def insert_figure_after(paragraph: Paragraph, image_path: Path, caption: str, style, width_inches: float) -> None:
    image_p = insert_paragraph_after(paragraph)
    image_p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    image_p.add_run().add_picture(str(image_path), width=Inches(width_inches))
    caption_p = insert_paragraph_after(image_p)
    caption_p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    if style is not None:
        caption_p.style = style
    run = caption_p.add_run(caption)
    run.bold = True


def document_has_text(doc: Document, text: str) -> bool:
    return any(text in paragraph.text for paragraph in doc.paragraphs)


def set_cell_text(cell, text: str) -> None:
    for paragraph in cell.paragraphs:
        for run in paragraph.runs:
            run.text = ""
    if cell.paragraphs:
        paragraph = cell.paragraphs[0]
    else:
        paragraph = cell.add_paragraph()
    if paragraph.runs:
        paragraph.runs[0].text = text
    else:
        paragraph.add_run(text)


def harmonize_nonfunctional_requirement_table(doc: Document) -> None:
    for table in doc.tables:
        if len(table.rows) < 2 or len(table.columns) < 3:
            continue
        headers = [cell.text.strip() for cell in table.rows[0].cells]
        if headers[:3] != ["非功能需求", "当前证据", "论文写法"]:
            continue

        set_cell_text(table.rows[0].cells[1], "验证依据")
        set_cell_text(table.rows[0].cells[2], "需求满足情况")

        replacements = {
            "可用性": (
                "创作者、玩家、管理端自动化测试和浏览器取证材料",
                "主要用户流程在本地演示环境下具备连续操作能力",
            ),
            "剧情一致性": (
                "结构化剧情节点、时间线、记忆写入、一致性校验和终局证据",
                "基础状态约束已经建立，剧情推进和结算结果具有可追踪依据",
            ),
            "响应性能": (
                "动作中位耗时约 3.14 秒、较慢样本约 5.79 秒；AI 回复中位耗时约 2.81 秒、较慢样本约 10.20 秒",
                "当前本地采样能够反映性能边界，但低时延目标仍需继续优化",
            ),
            "多人匹配": (
                "三人可玩闭环和单次四人样例局验证结果",
                "系统已覆盖基础同局匹配场景，完整 4 至 8 人区间仍需补充多轮样本",
            ),
            "可维护性": (
                "前端、后端、AI 服务分层实现，接口和状态契约已整理",
                "系统模块边界较清晰，便于后续扩展创作、匹配和 AI 服务能力",
            ),
            "部署性": (
                "Docker Compose 配置可解析，本机原生运行入口具备访问记录",
                "系统具备基础部署配置，容器端到端联调和 Kubernetes 集群部署属于后续完善内容",
            ),
        }
        for row in table.rows[1:]:
            key = row.cells[0].text.strip()
            if key in replacements:
                evidence, status = replacements[key]
                set_cell_text(row.cells[1], evidence)
                set_cell_text(row.cells[2], status)
        return


def revise_docx_structure(docx_path: Path, assets: dict[str, Path]) -> Path:
    doc = Document(docx_path)
    style = caption_style(doc)

    harmonize_nonfunctional_requirement_table(doc)

    replacements = {
        "图4-2 创作者主流程活动图": "图4-4 创作者主流程活动图",
        "图4-3 玩家三人同局时序图": "图4-5 玩家三人同局时序图",
        "图4-4 玩家运行态状态图": "图4-7 玩家运行态状态图",
        "图4-5 AI NPC 响应防护链路图": "图4-8 AI NPC 响应防护链路图",
        "图4-5 创作者主流程活动图": "图4-4 创作者主流程活动图",
        "图4-6 玩家三人同局时序图": "图4-5 玩家三人同局时序图",
        "图4-4 PDM 物理数据模型": "图4-6 PDM 物理数据模型",
    }
    for paragraph in doc.paragraphs:
        stripped = paragraph.text.strip()
        if stripped in replacements:
            set_paragraph_text(paragraph, replacements[stripped])

    if not document_has_text(doc, "图4-2 系统模块交互图"):
        anchor = find_paragraph(doc, "功能模块之间的依赖关系体现为")
        insert_figure_after(anchor, assets["module"], "图4-2 系统模块交互图", style, 5.8)

    if not document_has_text(doc, "图4-3 CDM 概念数据模型"):
        anchor = find_paragraph(doc, "数据库设计遵循")
        insert_figure_after(anchor, assets["cdm"], "图4-3 CDM 概念数据模型", style, 5.8)

    if not document_has_text(doc, "图4-6 PDM 物理数据模型"):
        anchor = find_paragraph(doc, "创作域数据用于描述剧本静态结构")
        insert_figure_after(anchor, assets["pdm"], "图4-6 PDM 物理数据模型", style, 6.1)

    tmp_path = TMP_DIR / "thesis-revised-structure.docx"
    TMP_DIR.mkdir(parents=True, exist_ok=True)
    doc.save(tmp_path)
    return tmp_path


def paragraph_text(p: ET.Element) -> str:
    return "".join(t.text or "" for t in p.findall(f".//{{{W_NS}}}t")).strip()


def media_targets_by_caption(docx_path: Path) -> dict[str, str]:
    with ZipFile(docx_path) as z:
        doc = ET.fromstring(z.read("word/document.xml"))
        rels = ET.fromstring(z.read("word/_rels/document.xml.rels"))
    rid_to_target = {rel.attrib["Id"]: rel.attrib["Target"] for rel in rels}
    paras = doc.findall(f".//{{{W_NS}}}p")
    previous_image_target: str | None = None
    result: dict[str, str] = {}
    for p in paras:
        blips = p.findall(f".//{{{A_NS}}}blip")
        if blips:
            rid = blips[-1].attrib.get(f"{{{R_NS}}}embed")
            if rid:
                previous_image_target = rid_to_target.get(rid)
        text = paragraph_text(p)
        if text.startswith("图") and previous_image_target:
            result[text] = previous_image_target
            previous_image_target = None
    return result


def remove_comment_nodes(root: ET.Element) -> None:
    comment_tags = {
        f"{{{W_NS}}}commentRangeStart",
        f"{{{W_NS}}}commentRangeEnd",
        f"{{{W_NS}}}commentReference",
    }
    for child in list(root):
        if child.tag in comment_tags:
            root.remove(child)
        else:
            remove_comment_nodes(child)


def rewrite_docx_zip(docx_path: Path, replacements: dict[str, Path], output_path: Path) -> None:
    with ZipFile(docx_path, "r") as src:
        source_entries = {name: src.read(name) for name in src.namelist()}

    with ZipFile(output_path, "w", ZIP_DEFLATED) as dst:
        for name, data in source_entries.items():
            if name.startswith("word/comments"):
                continue
            if name in replacements:
                dst.writestr(name, replacements[name].read_bytes())
                continue
            if name == "word/document.xml":
                root = ET.fromstring(data)
                remove_comment_nodes(root)
                dst.writestr(name, ET.tostring(root, encoding="utf-8", xml_declaration=True))
                continue
            if name == "word/_rels/document.xml.rels":
                root = ET.fromstring(data)
                for rel in list(root):
                    rel_type = rel.attrib.get("Type", "")
                    if "comments" in rel_type:
                        root.remove(rel)
                dst.writestr(name, ET.tostring(root, encoding="utf-8", xml_declaration=True))
                continue
            if name == "[Content_Types].xml":
                root = ET.fromstring(data)
                for item in list(root):
                    part = item.attrib.get("PartName", "")
                    if part.startswith("/word/comments"):
                        root.remove(item)
                dst.writestr(name, ET.tostring(root, encoding="utf-8", xml_declaration=True))
                continue
            dst.writestr(name, data)


def main() -> None:
    ASSET_DIR.mkdir(parents=True, exist_ok=True)
    assets = {
        "usecase": ASSET_DIR / "figure-usecase-include.png",
        "module": ASSET_DIR / "figure-module-interaction.png",
        "activity": ASSET_DIR / "figure-creator-activity-fixed.png",
        "cdm": ASSET_DIR / "figure-cdm.png",
        "pdm": ASSET_DIR / "figure-pdm.png",
    }

    generate_usecase(assets["usecase"])
    generate_module_interaction(assets["module"])
    generate_activity(assets["activity"])
    generate_cdm(assets["cdm"])
    generate_pdm(assets["pdm"])

    structured_docx = revise_docx_structure(DOCX_PATH, assets)
    caption_targets = media_targets_by_caption(structured_docx)
    replacements: dict[str, Path] = {}
    for caption, asset_key in [
        ("图3-1 系统核心用例图", "usecase"),
        ("图4-2 系统模块交互图", "module"),
        ("图4-3 CDM 概念数据模型", "cdm"),
        ("图4-4 创作者主流程活动图", "activity"),
        ("图4-6 PDM 物理数据模型", "pdm"),
    ]:
        target = caption_targets.get(caption)
        if target:
            replacements[f"word/{target}"] = assets[asset_key]

    output_tmp = TMP_DIR / "thesis-revised-clean.docx"
    rewrite_docx_zip(structured_docx, replacements, output_tmp)
    shutil.copyfile(output_tmp, DOCX_PATH)
    for temp_path in (structured_docx, output_tmp):
        try:
            temp_path.unlink()
        except FileNotFoundError:
            pass
    print(f"updated {DOCX_PATH}")
    print("inserted captions:")
    for caption in [
        "图4-2 系统模块交互图",
        "图4-3 CDM 概念数据模型",
        "图4-4 创作者主流程活动图",
        "图4-5 玩家三人同局时序图",
        "图4-6 PDM 物理数据模型",
    ]:
        print(f"- {caption}")


if __name__ == "__main__":
    main()
