from __future__ import annotations

import shutil
import tempfile
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile
from xml.etree import ElementTree as ET

from docx import Document
from docx.enum.table import WD_TABLE_ALIGNMENT, WD_CELL_VERTICAL_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.oxml.table import CT_Tbl
from docx.oxml.text.paragraph import CT_P
from docx.shared import Inches, Pt
from docx.table import Table
from docx.text.paragraph import Paragraph


ROOT = Path(__file__).resolve().parents[1]
SOURCE_DOCX = ROOT / "output" / "doc" / "2026-毕业论文-按批注修订稿.docx"
OUTPUT_DOCX = ROOT / "output" / "doc" / "2026-毕业论文-按批注修订稿-数据库设计增强.docx"
ASSET_DIR = ROOT / "output" / "doc" / "revision-assets"
CDM_IMAGE = ASSET_DIR / "figure-cdm-professional-clean.png"
PDM_IMAGE = ASSET_DIR / "figure-pdm-professional-clean.png"
CDM_DOCX_IMAGE = ASSET_DIR / "figure-cdm-professional-docx.png"
PDM_DOCX_IMAGE = ASSET_DIR / "figure-pdm-professional-docx.png"

DB_NAME = "murder_mystery_game2"
W_NS = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
ET.register_namespace("w", W_NS)


Field = tuple[str, str, str, str]
TableDef = tuple[str, str, str, list[Field]]


CREATION_TABLES: list[TableDef] = [
    (
        "剧本主档表",
        "script",
        "保存剧本基础信息，是创作域根对象。",
        [
            ("id", "bigint", "否", "剧本主键"),
            ("title", "varchar(120)", "否", "剧本标题"),
            ("theme", "varchar(80)", "是", "题材标签"),
            ("world_type", "varchar(80)", "是", "世界观类型"),
            ("summary", "text", "是", "故事设定摘要"),
            ("player_count_min", "int", "是", "最少玩家人数"),
            ("player_count_max", "int", "是", "最多玩家人数"),
            ("expected_duration_minutes", "int", "是", "预计游玩时长"),
            ("status", "tinyint", "是", "内部状态"),
            ("publish_status", "varchar(32)", "是", "发布状态"),
            ("creator_id", "bigint", "是", "创作者用户标识"),
            ("current_version_id", "bigint", "是", "当前可编辑版本"),
            ("create_time", "datetime", "是", "创建时间"),
            ("update_time", "datetime", "是", "更新时间"),
        ],
    ),
    (
        "剧本版本表",
        "script_version",
        "保存剧本版本快照，支撑草稿编辑、发布审核和开局版本冻结。",
        [
            ("id", "bigint", "否", "版本主键"),
            ("script_id", "bigint", "否", "所属剧本"),
            ("version_no", "int", "否", "版本号"),
            ("status", "tinyint", "是", "内部状态"),
            ("release_status", "varchar(32)", "是", "发布流程状态"),
            ("release_note", "text", "是", "发布说明"),
            ("matching_requested", "tinyint(1)", "是", "审核后是否进入匹配"),
            ("source_version_id", "bigint", "是", "复制来源版本"),
            ("create_time", "datetime", "是", "创建时间"),
            ("update_time", "datetime", "是", "更新时间"),
        ],
    ),
    (
        "剧本角色定义表",
        "script_role",
        "记录玩家角色和 AI NPC 角色的结构化设定。",
        [
            ("id", "bigint", "否", "角色主键"),
            ("script_version_id", "bigint", "否", "所属剧本版本"),
            ("role_code", "varchar(64)", "是", "角色编码"),
            ("role_name", "varchar(80)", "否", "角色名称"),
            ("role_type", "varchar(32)", "否", "角色类型"),
            ("npc_enabled", "tinyint(1)", "是", "是否启用 AI NPC"),
            ("public_setting", "text", "是", "公开设定"),
            ("private_setting", "text", "是", "隐藏设定"),
            ("speaking_style", "varchar(120)", "是", "说话风格"),
            ("goals_json", "text", "是", "角色目标集合"),
            ("taboos_json", "text", "是", "角色禁忌集合"),
            ("initial_persona", "text", "是", "初始人格摘要"),
            ("visibility_scope", "varchar(32)", "是", "可见范围"),
        ],
    ),
    (
        "剧情节点表",
        "plot_node",
        "描述开场、调查、对质和结局等剧情阶段。",
        [
            ("id", "bigint", "否", "节点主键"),
            ("script_version_id", "bigint", "否", "所属剧本版本"),
            ("node_code", "varchar(64)", "否", "节点编码"),
            ("node_title", "varchar(120)", "是", "节点标题"),
            ("node_type", "varchar(32)", "是", "节点类型"),
            ("sort", "int", "是", "显示排序"),
            ("stage_order", "int", "是", "幕次顺序"),
            ("summary", "text", "是", "节点摘要"),
        ],
    ),
    (
        "剧情分支表",
        "plot_branch",
        "描述剧情分支、触发条件和目标节点。",
        [
            ("id", "bigint", "否", "分支主键"),
            ("script_version_id", "bigint", "否", "所属剧本版本"),
            ("from_node_id", "bigint", "是", "起始节点标识"),
            ("from_node_code", "varchar(64)", "是", "起始节点编码"),
            ("to_node_code", "varchar(64)", "是", "目标节点编码"),
            ("branch_code", "varchar(64)", "是", "分支编码"),
            ("branch_title", "varchar(120)", "是", "分支标题"),
            ("trigger_rule", "text", "是", "触发规则"),
            ("branch_status", "tinyint", "是", "分支状态"),
            ("locked_at", "datetime", "是", "锁定时间"),
        ],
    ),
    (
        "剧情线索表",
        "plot_clue",
        "保存线索定义、揭示阶段、可见规则和验证规则。",
        [
            ("id", "bigint", "否", "线索主键"),
            ("script_version_id", "bigint", "否", "所属剧本版本"),
            ("node_id", "bigint", "是", "关联剧情节点"),
            ("reveal_stage_code", "varchar(64)", "是", "揭示阶段编码"),
            ("clue_code", "varchar(64)", "是", "线索编码"),
            ("clue_title", "varchar(120)", "否", "线索标题"),
            ("visibility_scope", "text", "是", "可见规则"),
            ("verify_rule", "text", "是", "验证规则"),
            ("clue_status", "tinyint", "是", "线索状态"),
        ],
    ),
]


RUNTIME_TABLES: list[TableDef] = [
    (
        "匹配票据表",
        "match_ticket",
        "记录玩家一次入队请求及匹配状态。",
        [
            ("id", "bigint", "否", "票据主键"),
            ("player_id", "bigint", "否", "玩家标识"),
            ("script_id", "bigint", "否", "目标剧本"),
            ("status", "int", "否", "匹配状态"),
            ("wait_stage", "int", "是", "等待阶段"),
            ("room_id", "bigint", "是", "成局后关联房间"),
            ("enqueue_time", "datetime", "是", "入队时间"),
        ],
    ),
    (
        "候选成局结果表",
        "match_group_result",
        "记录一次候选成局或最终成局结果。",
        [
            ("id", "bigint", "否", "结果主键"),
            ("script_id", "bigint", "否", "目标剧本"),
            ("result_status", "int", "否", "成局结果状态"),
            ("room_id", "bigint", "是", "成功成局房间"),
            ("create_time", "datetime", "是", "创建时间"),
        ],
    ),
    (
        "游戏房间表",
        "game_room",
        "表示一次具体开局，绑定剧本版本和当前会话。",
        [
            ("id", "bigint", "否", "房间主键"),
            ("script_version_id", "bigint", "否", "绑定剧本版本"),
            ("room_code", "varchar(64)", "是", "房间编码"),
            ("room_status", "int", "否", "房间状态"),
            ("current_session_id", "bigint", "是", "当前剧情会话"),
            ("open_time", "datetime", "是", "开局时间"),
        ],
    ),
    (
        "房间玩家表",
        "room_player",
        "绑定房间、玩家和角色分配结果。",
        [
            ("id", "bigint", "否", "记录主键"),
            ("room_id", "bigint", "否", "所属房间"),
            ("player_id", "bigint", "否", "玩家标识"),
            ("role_id", "bigint", "是", "分配角色"),
            ("seat_no", "int", "是", "座位序号"),
            ("ready_status", "int", "是", "准备状态"),
        ],
    ),
    (
        "房间 NPC 绑定表",
        "room_npc_binding",
        "记录房间内 AI NPC 与角色定义的绑定关系。",
        [
            ("id", "bigint", "否", "记录主键"),
            ("room_id", "bigint", "否", "所属房间"),
            ("role_id", "bigint", "否", "NPC 角色标识"),
            ("npc_profile_key", "varchar(120)", "是", "AI 人设配置键"),
            ("binding_status", "int", "是", "绑定状态"),
        ],
    ),
    (
        "剧情会话表",
        "plot_session",
        "记录一场游戏的局内运行状态。",
        [
            ("id", "bigint", "否", "会话主键"),
            ("room_id", "bigint", "否", "所属房间"),
            ("script_version_id", "bigint", "否", "剧本版本"),
            ("current_node_id", "bigint", "是", "当前剧情节点"),
            ("session_status", "int", "否", "会话状态"),
            ("round_no", "int", "是", "当前轮次"),
            ("update_time", "datetime", "是", "更新时间"),
        ],
    ),
    (
        "阶段快照表",
        "session_stage_snapshot",
        "在阶段推进时固化剧情状态快照。",
        [
            ("id", "bigint", "否", "快照主键"),
            ("session_id", "bigint", "否", "所属会话"),
            ("stage_code", "varchar(64)", "否", "阶段编码"),
            ("current_node_id", "bigint", "是", "当前节点"),
            ("snapshot_version", "int", "是", "快照版本"),
            ("create_time", "datetime", "是", "创建时间"),
        ],
    ),
    (
        "分支状态表",
        "session_branch_state",
        "保存某场会话中各剧情分支的运行状态。",
        [
            ("id", "bigint", "否", "记录主键"),
            ("session_id", "bigint", "否", "所属会话"),
            ("branch_id", "bigint", "否", "剧情分支"),
            ("branch_status", "int", "否", "分支状态"),
            ("locked_at", "datetime", "是", "锁定时间"),
        ],
    ),
    (
        "线索状态表",
        "session_clue_state",
        "保存某场会话中每条线索的投放、发现和公开状态。",
        [
            ("id", "bigint", "否", "记录主键"),
            ("session_id", "bigint", "否", "所属会话"),
            ("clue_id", "bigint", "否", "线索定义"),
            ("clue_status", "int", "否", "线索状态"),
            ("holder_player_id", "bigint", "是", "当前持有玩家"),
            ("visible_scope", "text", "是", "当前可见范围"),
        ],
    ),
    (
        "会话事件日志表",
        "session_event_log",
        "记录玩家动作、NPC 回复、阶段推进和系统裁定等关键事件。",
        [
            ("id", "bigint", "否", "事件主键"),
            ("session_id", "bigint", "否", "所属会话"),
            ("event_type", "varchar(64)", "否", "事件类型"),
            ("speaker_type", "varchar(64)", "是", "发言方类型"),
            ("event_summary", "text", "是", "事件摘要"),
            ("create_time", "datetime", "是", "创建时间"),
        ],
    ),
    (
        "会话结算表",
        "session_settlement",
        "保存终局结算结果、结局类型和结算摘要。",
        [
            ("id", "bigint", "否", "结算主键"),
            ("session_id", "bigint", "否", "所属会话"),
            ("room_id", "bigint", "否", "所属房间"),
            ("script_version_id", "bigint", "否", "剧本版本"),
            ("ending_type", "varchar(64)", "是", "结局类型"),
            ("result_summary", "text", "是", "结算摘要"),
            ("settled_at", "datetime", "是", "结算时间"),
        ],
    ),
]


def iter_blocks(doc: Document):
    for child in doc.element.body.iterchildren():
        if isinstance(child, CT_P):
            yield Paragraph(child, doc)
        elif isinstance(child, CT_Tbl):
            yield Table(child, doc)


def body_text(block) -> str:
    return block.text.strip() if isinstance(block, Paragraph) else ""


def find_paragraph(doc: Document, text: str) -> Paragraph:
    for block in iter_blocks(doc):
        if isinstance(block, Paragraph) and block.text.strip() == text:
            style = block.style.name
            if "toc" not in style.lower() and "目录" not in style:
                return block
    raise ValueError(f"Cannot find paragraph: {text}")


def remove_between(start: Paragraph, end_text: str) -> None:
    node = start._p.getnext()
    while node is not None:
        candidate = node.getnext()
        para = Paragraph(node, start._parent) if node.tag == qn("w:p") else None
        if para is not None and para.text.strip() == end_text:
            break
        node.getparent().remove(node)
        node = candidate


def move_after(anchor, new_block):
    anchor._element.addnext(new_block._element)
    return new_block


def add_paragraph_after(doc: Document, anchor, text: str = "", style: str | None = None) -> Paragraph:
    para = doc.add_paragraph(text)
    if style and style in [s.name for s in doc.styles]:
        para.style = style
    anchor._element.addnext(para._p)
    return para


def add_caption_after(doc: Document, anchor, text: str):
    para = add_paragraph_after(doc, anchor, text, "Caption")
    para.alignment = WD_ALIGN_PARAGRAPH.CENTER
    for run in para.runs:
        run.font.name = "宋体"
        run._element.rPr.rFonts.set(qn("w:eastAsia"), "宋体")
        run.font.size = Pt(10.5)
    return para


def add_picture_after(doc: Document, anchor, image_path: Path, width_inches: float = 6.1):
    para = doc.add_paragraph()
    para.alignment = WD_ALIGN_PARAGRAPH.CENTER
    run = para.add_run()
    run.add_picture(str(image_path), width=Inches(width_inches))
    anchor._element.addnext(para._p)
    return para


def prepare_docx_image(source: Path, target: Path, max_width: int = 2600) -> Path:
    from PIL import Image

    with Image.open(source) as image:
        image = image.convert("RGB")
        if image.width > max_width:
            ratio = max_width / image.width
            image = image.resize((max_width, int(image.height * ratio)), Image.Resampling.LANCZOS)
        image.save(target, format="PNG", optimize=True)
    return target


def set_cell_shading(cell, fill: str) -> None:
    tc_pr = cell._tc.get_or_add_tcPr()
    shd = OxmlElement("w:shd")
    shd.set(qn("w:fill"), fill)
    tc_pr.append(shd)


def set_cell_width(cell, width_twips: int) -> None:
    tc_pr = cell._tc.get_or_add_tcPr()
    tc_w = tc_pr.first_child_found_in("w:tcW")
    if tc_w is None:
        tc_w = OxmlElement("w:tcW")
        tc_pr.append(tc_w)
    tc_w.set(qn("w:w"), str(width_twips))
    tc_w.set(qn("w:type"), "dxa")


def format_cell(cell, bold: bool = False, size: float = 8.5) -> None:
    cell.vertical_alignment = WD_CELL_VERTICAL_ALIGNMENT.CENTER
    for para in cell.paragraphs:
        para.alignment = WD_ALIGN_PARAGRAPH.CENTER
        for run in para.runs:
            run.font.name = "宋体"
            run._element.rPr.rFonts.set(qn("w:eastAsia"), "宋体")
            run.font.size = Pt(size)
            run.bold = bold


def add_field_table_after(doc: Document, anchor, number: int, table_def: TableDef):
    title, table_name, note, fields = table_def
    anchor = add_caption_after(doc, anchor, f"表4-{number} {title}（{table_name}）")
    table = doc.add_table(rows=len(fields) + 1, cols=6)
    table.style = "Table Grid"
    table.alignment = WD_TABLE_ALIGNMENT.CENTER
    table.autofit = True

    headers = ["数据库名", "表名", "字段名", "数据类型", "是否允许为空", "字段说明"]
    widths = [1350, 1450, 1600, 1400, 1100, 2850]
    for col_idx, text in enumerate(headers):
        cell = table.rows[0].cells[col_idx]
        cell.text = text
        set_cell_shading(cell, "D9EAF7")
        set_cell_width(cell, widths[col_idx])
        format_cell(cell, bold=True, size=8.5)

    for row_idx, (field, data_type, nullable, desc) in enumerate(fields, start=1):
        values = [DB_NAME, table_name, field, data_type, nullable, desc]
        for col_idx, text in enumerate(values):
            cell = table.rows[row_idx].cells[col_idx]
            cell.text = text
            set_cell_width(cell, widths[col_idx])
            format_cell(cell, size=8.0 if col_idx in (0, 1, 2) else 8.5)

    anchor._element.addnext(table._tbl)
    anchor = table
    para = add_paragraph_after(doc, anchor, f"{title}用于{note}", "章节 内容")
    return para


def normalize_body_paragraph(para: Paragraph) -> None:
    para.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
    for run in para.runs:
        run.font.name = "宋体"
        run._element.rPr.rFonts.set(qn("w:eastAsia"), "宋体")
        run.font.size = Pt(10.5)


def insert_cdm_section(doc: Document) -> None:
    heading = find_paragraph(doc, "4.1.3 数据库概念数据模型")
    remove_between(heading, "4.2 详细设计")
    anchor = heading
    intro = (
        "数据库设计遵循“创作期定义数据”和“开局后会话事实”分离的原则。"
        "创作域用于保存剧本、版本、角色、剧情节点、剧情分支和线索等静态定义；"
        "匹配与房间域用于记录玩家入队、成局、房间和角色分配；"
        "会话域用于沉淀剧情推进、线索变化、事件日志和结算结果。"
        "该结构可以保证剧本定义、匹配过程和局内运行事实分别可追踪，便于后续审计、复盘和测试。"
    )
    anchor = add_paragraph_after(doc, anchor, intro, "章节 内容")
    normalize_body_paragraph(anchor)
    anchor = add_picture_after(doc, anchor, CDM_DOCX_IMAGE)
    anchor = add_caption_after(doc, anchor, "图4-3 CDM 概念数据模型")
    relation = (
        "从关系上看，剧本主档与剧本版本是一对多关系；剧本版本与角色、剧情节点、剧情分支和线索是一对多关系；"
        "匹配票据在成功成局后关联房间；房间下包含房间玩家、AI NPC 绑定和剧情会话；"
        "剧情会话继续关联阶段快照、分支状态、线索状态、事件日志和结算结果。"
        "这种设计把“可复用的剧本定义”和“某一局的运行结果”分开管理，避免运行数据反向污染创作数据。"
    )
    anchor = add_paragraph_after(doc, anchor, relation, "章节 内容")
    normalize_body_paragraph(anchor)
    redis = (
        "Redis 主要用于匹配队列、候选局、在线态和局内热上下文，不作为长期事实源；"
        "向量检索适配层用于长期语义记忆和国风知识片段检索，与 MySQL 中的结构化事实相互补充。"
    )
    anchor = add_paragraph_after(doc, anchor, redis, "章节 内容")
    normalize_body_paragraph(anchor)


def update_flow_captions(doc: Document) -> None:
    replacements = {
        "图4-4 创作者主流程活动图": "图4-4 创作者主流程活动图",
        "图4-5 玩家三人同局时序图": "图4-5 玩家三人同局时序图",
    }
    for para in doc.paragraphs:
        t = para.text.strip()
        if t in replacements:
            para.text = replacements[t]


def insert_database_detail_section(doc: Document) -> None:
    heading = find_paragraph(doc, "4.2.2 数据库详细设计")
    remove_between(heading, "4.2.3 接口详细设计")
    anchor = heading

    lead = (
        "数据库详细设计以 PDM 物理模型为依据，采用 MySQL 8.0 作为结构化事实源。"
        "下列数据表按照样文中的字段清单方式展开，分别列出数据库名、表名、字段名、数据类型、是否允许为空和字段说明，"
        "用于说明系统核心业务数据的存储结构。"
    )
    anchor = add_paragraph_after(doc, anchor, lead, "章节 内容")
    normalize_body_paragraph(anchor)
    anchor = add_picture_after(doc, anchor, PDM_DOCX_IMAGE)
    anchor = add_caption_after(doc, anchor, "图4-6 PDM 物理数据模型")

    anchor = add_paragraph_after(
        doc,
        anchor,
        "其中，创作域数据表主要服务于剧本创作、版本管理和发布审核；匹配与会话数据表主要服务于玩家入队、成局、局内互动和结算复盘。",
        "章节 内容",
    )
    normalize_body_paragraph(anchor)

    anchor = add_paragraph_after(doc, anchor, "4.2.2.1 创作域数据表设计", "Heading 3")
    anchor = add_paragraph_after(
        doc,
        anchor,
        "创作域采用“剧本主档 + 剧本版本 + 结构化剧情内容”的组织方式，保证创作者可以持续编辑草稿，同时已发布或已开局的版本保持稳定。",
        "章节 内容",
    )
    normalize_body_paragraph(anchor)
    table_number = 1
    for table_def in CREATION_TABLES:
        anchor = add_field_table_after(doc, anchor, table_number, table_def)
        table_number += 1

    anchor = add_paragraph_after(doc, anchor, "4.2.2.2 匹配与会话数据表设计", "Heading 3")
    anchor = add_paragraph_after(
        doc,
        anchor,
        "匹配与会话域记录玩家从入队到结算的运行事实。匹配阶段以票据为起点，成局后生成房间和剧情会话，局内阶段变化、线索状态、关键事件和结算结果均以独立表保存。",
        "章节 内容",
    )
    normalize_body_paragraph(anchor)
    for table_def in RUNTIME_TABLES:
        anchor = add_field_table_after(doc, anchor, table_number, table_def)
        table_number += 1

    anchor = add_paragraph_after(
        doc,
        anchor,
        "综上，创作期定义数据、匹配过程数据和局内运行事实分别落表，既能够支持创作者反复修改和版本发布，也能够支撑玩家局内互动、AI NPC 回复、状态回放和管理员审核追踪。",
        "章节 内容",
    )
    normalize_body_paragraph(anchor)


def set_update_fields_on_open(path: Path) -> None:
    with ZipFile(path, "r") as src:
        entries = {name: src.read(name) for name in src.namelist()}

    settings_name = "word/settings.xml"
    root = ET.fromstring(entries[settings_name])
    update = root.find(f"{{{W_NS}}}updateFields")
    if update is None:
        update = ET.Element(f"{{{W_NS}}}updateFields")
        root.insert(0, update)
    update.set(f"{{{W_NS}}}val", "true")
    entries[settings_name] = ET.tostring(root, encoding="utf-8", xml_declaration=True)

    with tempfile.NamedTemporaryFile(delete=False, suffix=".docx") as tmp:
        tmp_path = Path(tmp.name)
    try:
        with ZipFile(tmp_path, "w", ZIP_DEFLATED) as dst:
            for name, data in entries.items():
                dst.writestr(name, data)
        shutil.move(str(tmp_path), path)
    finally:
        if tmp_path.exists():
            tmp_path.unlink()


def main() -> None:
    if not SOURCE_DOCX.exists():
        raise FileNotFoundError(SOURCE_DOCX)
    if not CDM_IMAGE.exists():
        raise FileNotFoundError(CDM_IMAGE)
    if not PDM_IMAGE.exists():
        raise FileNotFoundError(PDM_IMAGE)
    prepare_docx_image(CDM_IMAGE, CDM_DOCX_IMAGE)
    prepare_docx_image(PDM_IMAGE, PDM_DOCX_IMAGE)

    OUTPUT_DOCX.parent.mkdir(parents=True, exist_ok=True)
    shutil.copy2(SOURCE_DOCX, OUTPUT_DOCX)
    doc = Document(OUTPUT_DOCX)
    insert_cdm_section(doc)
    update_flow_captions(doc)
    insert_database_detail_section(doc)
    doc.save(OUTPUT_DOCX)
    set_update_fields_on_open(OUTPUT_DOCX)
    print(OUTPUT_DOCX)


if __name__ == "__main__":
    main()
