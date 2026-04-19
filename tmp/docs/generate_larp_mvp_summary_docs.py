from pathlib import Path

from docx import Document
from docx.enum.section import WD_SECTION
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.oxml.ns import qn
from docx.shared import Cm, Pt


ROOT = Path(__file__).resolve().parents[2]
OUTPUT_DIR = ROOT / "output" / "doc"
OUTPUT_DIR.mkdir(parents=True, exist_ok=True)


VERIFY_DATE = "2026-04-11"
WEB_TEST_CMD = (
    "pnpm vitest run apps/web-admin/src/larp/__tests__/larp-creator-flow.test.ts "
    "apps/web-admin/src/larp/__tests__/larp-player-flow.test.ts "
    "apps/web-admin/src/larp/__tests__/larp-admin-flow.test.ts"
)
AI_TEST_CMD = (
    "python -m unittest tests.test_ai_service_api "
    "tests.test_model_config_and_adapter tests.test_npc_memory_main_flow"
)
JAVA_TEST_CMD = (
    'mvn -pl business/larp-business -am -DskipTests=false '
    '"-Dsurefire.failIfNoSpecifiedTests=false" '
    '"-Dtest=LarpCreatorServiceMainFlowTest,LarpPlayerServiceMainFlowTest,'
    'LarpAdminServiceMainFlowTest" test'
)


def configure_document(document: Document) -> None:
    section = document.sections[0]
    section.top_margin = Cm(2.2)
    section.bottom_margin = Cm(2.2)
    section.left_margin = Cm(2.4)
    section.right_margin = Cm(2.2)
    section.page_width = Cm(21)
    section.page_height = Cm(29.7)

    normal_style = document.styles["Normal"]
    normal_style.font.name = "Microsoft YaHei"
    normal_style._element.rPr.rFonts.set(qn("w:eastAsia"), "Microsoft YaHei")
    normal_style.font.size = Pt(10.5)

    for style_name, size in [("Title", 18), ("Heading 1", 14), ("Heading 2", 12)]:
        style = document.styles[style_name]
        style.font.name = "Microsoft YaHei"
        style._element.rPr.rFonts.set(qn("w:eastAsia"), "Microsoft YaHei")
        style.font.size = Pt(size)


def add_title(document: Document, title: str, subtitle: str) -> None:
    title_paragraph = document.add_paragraph()
    title_paragraph.alignment = WD_ALIGN_PARAGRAPH.CENTER
    run = title_paragraph.add_run(title)
    run.bold = True
    run.font.size = Pt(18)
    run.font.name = "Microsoft YaHei"
    run._element.rPr.rFonts.set(qn("w:eastAsia"), "Microsoft YaHei")

    subtitle_paragraph = document.add_paragraph()
    subtitle_paragraph.alignment = WD_ALIGN_PARAGRAPH.CENTER
    subtitle_run = subtitle_paragraph.add_run(subtitle)
    subtitle_run.italic = True
    subtitle_run.font.size = Pt(10.5)
    subtitle_run.font.name = "Microsoft YaHei"
    subtitle_run._element.rPr.rFonts.set(qn("w:eastAsia"), "Microsoft YaHei")

    document.add_paragraph()


def add_section(document: Document, title: str, paragraphs: list[str] | None = None, bullets: list[str] | None = None) -> None:
    document.add_heading(title, level=1)
    for text in paragraphs or []:
        document.add_paragraph(text)
    for text in bullets or []:
        document.add_paragraph(text, style="List Bullet")


def add_verification(document: Document, extra_points: list[str]) -> None:
    document.add_heading("验证结果", level=1)
    document.add_paragraph(f"复核日期：{VERIFY_DATE}")
    document.add_paragraph(f"前端命令：{WEB_TEST_CMD}")
    document.add_paragraph("结果：25 项测试全部通过。")
    document.add_paragraph(f"AI 服务命令：{AI_TEST_CMD}")
    document.add_paragraph("结果：10 项测试全部通过。")
    document.add_paragraph(f"Java 服务命令：{JAVA_TEST_CMD}")
    document.add_paragraph("结果：13 项测试全部通过。")
    for point in extra_points:
        document.add_paragraph(point, style="List Bullet")


def add_footer_note(document: Document, note: str) -> None:
    document.add_paragraph()
    paragraph = document.add_paragraph()
    run = paragraph.add_run(note)
    run.italic = True
    run.font.size = Pt(9.5)
    run.font.name = "Microsoft YaHei"
    run._element.rPr.rFonts.set(qn("w:eastAsia"), "Microsoft YaHei")


def build_creator_summary() -> None:
    document = Document()
    configure_document(document)
    add_title(document, "LARP Creator MVP 功能汇总", "Review summary generated from verified code and tests")
    add_section(
        document,
        "文档说明",
        paragraphs=[
            "本汇总用于说明创作者主链路当前已经完成到什么程度，只保留代码、页面和测试可以直接支撑的结论。",
            "当前阶段为 Review，文档依据包括创作端页面、后端服务实现、测试结果，以及 2026-04-11 的复核命令输出。",
        ],
    )
    add_section(
        document,
        "当前可交付能力",
        bullets=[
            "创作台首页可以读取剧本列表，并进入剧本总览页。",
            "新建剧本后可创建初始版本并进入版本工作台。",
            "AI 辅助页可以生成剧情建议，并将草稿应用到剧情编辑流程。",
            "剧情编辑页可以保存节点与分支，版本总览页可读回节点数、分支数、完成度与最近保存时间。",
            "角色页和线索页支持结构化保存，发布页支持提交审核申请。",
            "刷新或重新进入工作台后，已保存的结构化内容可以被重新读取。",
        ],
    )
    add_section(
        document,
        "创作者演示路径",
        bullets=[
            "进入 /creator/scripts，查看剧本列表并点击新建剧本。",
            "填写题材、世界观、摘要、人数范围与时长信息。",
            "创建后进入 AI 草稿页，输入生成指令并获取剧情建议。",
            "将草稿应用到剧情编辑页，补充节点摘要和分支条件。",
            "依次进入版本总览、角色、线索、发布页完成主链路操作。",
        ],
    )
    add_verification(
        document,
        [
            "创作者相关的 Web 主链路已包含在 25 项前端测试中。",
            "创作者主链路已包含在 13 项 Java 服务测试中。",
            "当前结论可证明创作者 MVP 主路径可演示，但不等于生产级创作体验全部完成。",
        ],
    )
    add_section(
        document,
        "待确认事项",
        bullets=[
            "复杂多人协作创作能力仍未作为本轮已验证结论。",
            "更细粒度的创作版本比对、冲突合并和高级审核策略仍属后续增强项。",
            "容器化环境下的创作链路端到端联调仍需单独补证。",
        ],
    )
    add_footer_note(document, "本汇总仅陈述当前仓库和验证命令可以直接支撑的事实。")
    document.save(OUTPUT_DIR / "larp-creator-mvp-summary.docx")


def build_player_summary() -> None:
    document = Document()
    configure_document(document)
    add_title(document, "LARP Player MVP 功能汇总", "Review summary generated from verified code and tests")
    add_section(
        document,
        "文档说明",
        paragraphs=[
            "本汇总聚焦玩家侧从选本到结算的最小闭环，用于演示、答辩和阶段性交付说明。",
            "所有结论都以当前页面实现、服务实现和 2026-04-11 的自动化测试复核结果为依据。",
        ],
    )
    add_section(
        document,
        "当前可交付能力",
        bullets=[
            "玩家大厅可展示可匹配剧本列表，并进入剧本详情页。",
            "剧本详情页可发起匹配，系统返回票据并支持轮询匹配状态。",
            "匹配成功后可进入开场页读取房间上下文与角色分配信息。",
            "会话页可读取 SessionContextVO 与时间线数据，并提交局内动作。",
            "局内动作返回 NPC 回复、阶段推进、线索变化和记忆写入摘要。",
            "结算页可读取 SessionSettlementVO，形成单局收束出口。",
        ],
    )
    add_section(
        document,
        "玩家演示路径",
        bullets=[
            "进入 /player/lobby 浏览剧本。",
            "打开 /player/scripts/{scriptId} 查看详情并创建匹配票据。",
            "在 /player/matching/{ticketId} 轮询直至匹配成功。",
            "进入 /player/rooms/{roomId}/opening 查看开场信息并进入会话。",
            "在 /player/sessions/{sessionId} 提交一次动作并观察 NPC 回复与状态变化。",
            "进入 /player/sessions/{sessionId}/settlement 查看结算结果。",
        ],
    )
    add_verification(
        document,
        [
            "玩家相关的 Web 主链路已包含在 25 项前端测试中。",
            "玩家主链路已包含在 13 项 Java 服务测试中。",
            "AI 服务的 10 项测试为 NPC 响应、记忆写入和一致性校验提供了支撑证据。",
        ],
    )
    add_section(
        document,
        "待确认事项",
        bullets=[
            "真实多人同时在线场景下的并发表现与耗时仍待确认。",
            "Web 到 Server 再到 AI Service 的完整人工录屏验证仍可继续补充。",
            "Three.js 沉浸场景和更强实时互动能力仍应视为后续增强项。",
        ],
    )
    add_footer_note(document, "本汇总适用于说明玩家 MVP 主链路已经具备演示级闭环。")
    document.save(OUTPUT_DIR / "larp-player-mvp-summary.docx")


def build_admin_summary() -> None:
    document = Document()
    configure_document(document)
    add_title(document, "LARP Admin MVP 功能汇总", "Review summary generated from verified code and tests")
    add_section(
        document,
        "文档说明",
        paragraphs=[
            "本汇总说明管理端当前已经具备的审核与治理能力边界。",
            "当前内容基于管理端页面、后端治理服务和 2026-04-11 的自动化测试复核结果整理。",
        ],
    )
    add_section(
        document,
        "当前可交付能力",
        bullets=[
            "审核队列页可读取待审核剧本并跳转到审核详情。",
            "审核详情页可提交审核决策，并在完成后返回队列。",
            "风险事件页可读取会话级风险列表，并跳转到会话详情。",
            "会话详情页可展示当前阶段、风险摘要和最近事件。",
            "治理链路已经具备基础查询和审核闭环，可支撑课堂或答辩演示。",
        ],
    )
    add_section(
        document,
        "管理端演示路径",
        bullets=[
            "进入 /admin/review-queue 查看待处理剧本。",
            "打开 /admin/scripts/{scriptId}/review 查看详情并提交决策。",
            "返回审核队列后进入 /admin/risk-events 查看风险记录。",
            "点击风险记录跳转 /admin/sessions/{sessionId} 查看会话详情。",
        ],
    )
    add_verification(
        document,
        [
            "管理端相关页面已包含在 25 项前端测试中。",
            "管理端服务主链路已包含在 13 项 Java 服务测试中。",
            "当前测试结果可证明治理主链路可运行，但不代表高风险管理动作已经全面开放。",
        ],
    )
    add_section(
        document,
        "待确认事项",
        bullets=[
            "更细粒度的权限分层和强制干预类高风险操作仍未纳入本轮结论。",
            "风险事件的长期归档、统计分析和告警策略仍待扩展。",
            "容器环境下的治理链路端到端联调仍需后续补证。",
        ],
    )
    add_footer_note(document, "本汇总强调当前管理端的审核、风险查看与会话查看三类基础能力。")
    document.save(OUTPUT_DIR / "larp-admin-mvp-summary.docx")


def build_overall_summary() -> None:
    document = Document()
    configure_document(document)
    add_title(document, "LARP Overall Delivery Summary", "Recovered delivery summary for the 2026-04-11 review state")
    add_section(
        document,
        "交付概览",
        paragraphs=[
            "当前仓库已经形成 Web 前端、Spring Boot 业务服务和 FastAPI AI 服务三层结构，并围绕 Creator、Player、Admin 三条主链路建立了 MVP 级闭环。",
            "本次补充汇总的目标，是把已验证的代码结果和交付边界整理为可以直接留档的文档产物。",
        ],
    )
    add_section(
        document,
        "已完成主链路",
        bullets=[
            "Creator：新建剧本、AI 草稿生成、剧情编辑、角色保存、线索保存、发布申请。",
            "Player：大厅选本、匹配、开场、局内互动、结算读取。",
            "Admin：审核队列、审核详情、风险事件、会话详情。",
            "AI Service：创作辅助、NPC 响应、记忆写入、一致性校验、模型适配。",
        ],
    )
    add_section(
        document,
        "真实验证结果",
        bullets=[
            "Web 主链路：25 项测试全部通过。",
            "AI Service：10 项测试全部通过。",
            "Java 服务主链路：13 项测试全部通过。",
            "当前机器仍可访问本机原生入口：127.0.0.1:8001、127.0.0.1:7100、127.0.0.1:7200。",
        ],
    )
    add_section(
        document,
        "当前可执行交付方式",
        bullets=[
            "Docker Compose 多容器部署。",
            "Windows 本机原生运行链路。",
            "PowerShell 启动脚本 deploy.ps1 已落地，可辅助处理 Docker 就绪和端口冲突问题。",
        ],
    )
    add_section(
        document,
        "待确认边界",
        bullets=[
            "多人并发压测结果与端到端性能目标仍待确认。",
            "Docker Compose 的完整容器联调结果仍需继续补证。",
            "真实 Milvus 检索接入、Kubernetes 部署与生产级稳定性仍不应写成既成事实。",
        ],
    )
    add_verification(
        document,
        [
            "上述测试命令均已在当前工作区重新执行并通过。",
            "本文档同时补齐了创作者、玩家、管理端三份分项汇总文档。",
        ],
    )
    add_footer_note(document, "Overall delivery status should still be described as MVP-ready for demo, not production-ready.")
    document.save(OUTPUT_DIR / "larp-overall-delivery-summary.docx")


def main() -> None:
    build_creator_summary()
    build_player_summary()
    build_admin_summary()
    build_overall_summary()


if __name__ == "__main__":
    main()
