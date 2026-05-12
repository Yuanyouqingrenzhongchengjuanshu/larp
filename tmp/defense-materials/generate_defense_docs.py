from __future__ import annotations

from pathlib import Path

from docx import Document
from docx.enum.table import WD_TABLE_ALIGNMENT, WD_CELL_VERTICAL_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Cm, Pt, RGBColor


ROOT = Path("E:/Users/86186/Desktop/grauduation_code/triflow-main")
OUT = ROOT / "output" / "defense-materials"
SHOT = ROOT / "output" / "run-logs" / "defense-demo"
OUT.mkdir(parents=True, exist_ok=True)


def set_font(run, size=10.5, bold=False, color=None):
    run.font.name = "Microsoft YaHei"
    run._element.rPr.rFonts.set(qn("w:eastAsia"), "Microsoft YaHei")
    run.font.size = Pt(size)
    run.bold = bold
    if color:
        run.font.color.rgb = RGBColor(*color)


def configure(doc: Document):
    section = doc.sections[0]
    section.top_margin = Cm(2)
    section.bottom_margin = Cm(1.8)
    section.left_margin = Cm(2.2)
    section.right_margin = Cm(2.0)
    section.page_width = Cm(21)
    section.page_height = Cm(29.7)

    for style_name, size in [("Normal", 10.5), ("Title", 18), ("Heading 1", 15), ("Heading 2", 12.5)]:
        style = doc.styles[style_name]
        style.font.name = "Microsoft YaHei"
        style._element.rPr.rFonts.set(qn("w:eastAsia"), "Microsoft YaHei")
        style.font.size = Pt(size)


def title(doc: Document, main: str, sub: str):
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    r = p.add_run(main)
    set_font(r, 18, True, (23, 32, 42))
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    r = p.add_run(sub)
    set_font(r, 10.5, False, (88, 100, 112))
    doc.add_paragraph()


def h1(doc: Document, text: str):
    p = doc.add_heading("", level=1)
    r = p.add_run(text)
    set_font(r, 15, True, (23, 32, 42))


def h2(doc: Document, text: str):
    p = doc.add_heading("", level=2)
    r = p.add_run(text)
    set_font(r, 12.5, True, (184, 137, 62))


def para(doc: Document, text: str, bold=False):
    p = doc.add_paragraph()
    r = p.add_run(text)
    set_font(r, 10.5, bold)
    p.paragraph_format.line_spacing = 1.25
    return p


def bullet(doc: Document, text: str, level=0):
    p = doc.add_paragraph(style="List Bullet")
    p.paragraph_format.left_indent = Cm(0.7 + level * 0.5)
    r = p.add_run(text)
    set_font(r, 10.2)


def shade(cell, fill: str):
    tc_pr = cell._tc.get_or_add_tcPr()
    shd = OxmlElement("w:shd")
    shd.set(qn("w:fill"), fill)
    tc_pr.append(shd)


def table(doc: Document, headers: list[str], rows: list[list[str]], widths: list[float] | None = None):
    tbl = doc.add_table(rows=1, cols=len(headers))
    tbl.alignment = WD_TABLE_ALIGNMENT.CENTER
    tbl.style = "Table Grid"
    for index, header in enumerate(headers):
        cell = tbl.rows[0].cells[index]
        shade(cell, "17202A")
        p = cell.paragraphs[0]
        p.alignment = WD_ALIGN_PARAGRAPH.CENTER
        r = p.add_run(header)
        set_font(r, 9.5, True, (255, 255, 255))
        if widths:
            cell.width = Cm(widths[index])
    for row in rows:
        cells = tbl.add_row().cells
        for index, value in enumerate(row):
            cells[index].vertical_alignment = WD_CELL_VERTICAL_ALIGNMENT.TOP
            if widths:
                cells[index].width = Cm(widths[index])
            p = cells[index].paragraphs[0]
            r = p.add_run(value)
            set_font(r, 9.2)
    doc.add_paragraph()
    return tbl


def add_image(doc: Document, filename: str, caption: str):
    path = SHOT / filename
    if not path.exists():
        return
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    doc.add_picture(str(path), width=Cm(14.8))
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    r = p.add_run(caption)
    set_font(r, 9, False, (88, 100, 112))


def build_demo_script():
    doc = Document()
    configure(doc)
    title(doc, "沉浸式国风剧本杀平台答辩演示流程剧本", "PPT 演示 + 项目演示 + 问答过渡稿")

    h1(doc, "一、演示总节奏")
    table(
        doc,
        ["阶段", "建议时长", "目标"],
        [
            ["PPT 汇报", "6-8 分钟", "讲清问题、架构、创作者链路、玩家链路、验证证据和边界。"],
            ["项目演示", "6-10 分钟", "现场跑创作者页内 AI 辅助、角色设定、三人匹配、会话动作、结算页。"],
            ["随机问答", "5-10 分钟", "用证据回答，主动说明当前是 MVP 演示级闭环，不夸大生产级能力。"],
        ],
        [3.2, 3.2, 10.5],
    )
    bullet(doc, "演示入口：http://127.0.0.1:7200。后端端口 7100，AI 服务端口 8001，Redis 6379。")
    bullet(doc, "演示账号：root/root；玩家 jack/root、mask/root、chen/root。")
    bullet(doc, "房间号、会话号现场重跑时可能递增；截图证据中为房间 7001、会话 8001。")
    bullet(doc, "遇到网络或 AI 接口变慢时，先切到已取证截图讲解，再回到项目页面；不要现场删除已验证样例数据。")

    h1(doc, "二、PPT 演示讲法")
    table(
        doc,
        ["页码", "标题", "讲法"],
        [
            ["1", "封面", "说明题目、技术栈和答辩路线：项目目标、项目演示、随机问答。"],
            ["2", "项目目标", "强调系统目标是把创作、组局、互动、收束做成可验证闭环。"],
            ["3", "系统架构", "解释 Vue 前端、Spring Boot 业务服务、FastAPI AI 服务、MySQL/Redis 的职责边界。"],
            ["4", "创作者链路", "用版本总览页说明剧本资产被结构化管理。"],
            ["5", "AI 创作", "讲 AI 只生成候选，由创作者选择性采纳；顺带说明角色删除和底部添加的 UX 修正。"],
            ["6", "玩家链路", "讲大厅选本、按 scriptId 匹配、同房间会话和结算页。"],
            ["7", "演示剧本", "作为现场操作备忘，按角色输入内容推进。"],
            ["8", "验证证据", "列测试结果和 JSON 证据，主动说明 AI p95 未达 2 秒。"],
            ["9", "边界与问答", "收束答辩口径，强调不夸大生产级能力。"],
        ],
        [1.2, 4.2, 10.8],
    )

    h1(doc, "三、项目演示流程 A：创作者端")
    table(
        doc,
        ["步骤", "点击 / 输入", "预期画面", "讲解词"],
        [
            ["A1", "打开 127.0.0.1:7200，使用 root/root 登录。", "进入平台首页，可看到顶部标签和创作台入口。", "先用管理员/创作者账号演示创作工作台，避免现场重新造数。"],
            ["A2", "点击“创作台”，打开《灯影旧契》。", "出现剧本列表或剧本总览页。", "这里使用已验证样例《灯影旧契》，确保演示稳定。"],
            ["A3", "进入“版本总览”。", "展示 100% 完成度、4 个剧情节点、4 条主干分支、RELEASED 状态。", "版本总览承担创作工作台的入口，能读回角色、剧情、线索、发布状态。"],
            ["A4", "点击左侧“角色设定”。", "上方显示 AI NPC 出场说明；每个角色卡右上角有“删除角色”。页面底部有“添加玩家角色 / 添加 AI NPC”。", "这里展示前面反馈修正：不是只有添加角色，已有角色也能删除；添加按钮放到底部，滚动编辑后不用回顶部。"],
            ["A5", "可选：在副本或新建草稿里点击“添加玩家角色”。", "底部新增一个玩家角色卡，含角色名称、类型、公开/私有设定、目标、禁忌等字段。", "正式答辩建议只指示按钮，不修改《灯影旧契》样例；如果老师要求操作，先新建临时草稿。"],
            ["A6", "点击某个角色的“删除角色”。", "浏览器确认框显示“确认删除「角色名」吗？”；确认后该角色卡从列表移除。", "删除动作有确认保护，避免误删；删除后保存才会持久化。"],
            ["A7", "点击“AI 补全此角色”，输入：表面守规矩、实际知道旧契藏处的账房 NPC。点击“生成候选角色”。", "页面内出现 AI 角色候选，含公开设定、私有设定、说话风格、角色目标、禁忌边界，并提供“采纳到当前角色”。", "AI 不是直接改库，而是生成候选，创作者决定是否采纳。"],
            ["A8", "点击左侧“剧情编排”，再点击“AI 辅助剧情”。", "剧情节点画布上方展开 AI 剧情辅助面板。", "这里可以输入模糊剧情意图，系统生成候选节点和分支。"],
            ["A9", "输入：给调查阶段增加一个账册与灯牌时间线矛盾的分支。", "出现候选节点/分支后，创作者可采纳、插入当前草稿或关闭面板。", "关键是 AI 辅助局部创作，不覆盖已有主线。"],
            ["A10", "进入“发布申请”。", "展示发布状态、完整性提示、可提交审核的入口。", "创作者链路从主档、角色、剧情、线索走到发布申请，形成创作闭环。"],
        ],
        [1.2, 5.2, 5.2, 5.8],
    )
    add_image(doc, "creator_version_overview.png", "图 1 创作者版本总览页")
    add_image(doc, "creator_roles.png", "图 2 角色设定页：删除角色与底部添加按钮")

    h1(doc, "四、项目演示流程 B：玩家三人局")
    para(doc, "建议准备三个浏览器上下文或三个浏览器窗口，分别登录 jack/root、mask/root、chen/root。若现场只用一个窗口，可先展示 jack 的页面，再使用已取证截图说明另外两名玩家已进入同一房间。")
    table(
        doc,
        ["角色", "点击 / 输入", "触发效果", "讲解词"],
        [
            ["三名玩家", "进入“玩家大厅”，打开《灯影旧契》，点击匹配/发起匹配。", "匹配页轮询状态；人数凑齐后显示 3/3、房间号和接受弹窗。", "当前匹配按 scriptId 聚合，不按兴趣标签和游戏偏好分池。"],
            ["三名玩家", "点击接受或进入房间。", "进入同一剧本房间和同一会话，系统分配唯一角色。", "共享房间、共享时间线、唯一角色是玩家链路的核心。"],
            ["玩家 1 jack", "行动类型选“说话”，输入：我先观察四周，再向关键 NPC 追问最不合理的细节。点击发送。", "玩家气泡出现在聊天区；时间线记录动作；右侧仍显示 NPC、线索和 Three.js 轻场景。", "第一步让老师看到聊天式互动和场景同步。"],
            ["玩家 2 mask", "行动类型选“调查”，输入：我检查旧账残页和灯牌，找出时间线矛盾。点击发送。", "AI/NPC 回复后，侧栏线索状态可能出现 VISIBLE/DISCOVERED，阶段推进到调查追问。", "第二步强调线索和阶段不是纯文字，而是会回写会话上下文。"],
            ["玩家 3 chen", "行动类型选“使用线索”，输入：我公开旧契残页、三更口供和账册撕痕，质问陆青瓷为什么转移调查方向。点击发送。", "会话推进到祠堂对质；出现结算入口后点击“查看结算页”。", "第三步把证据链收束到对质和结算。"],
            ["任一玩家", "点击右侧“查看结算页”。", "打开“本局结算结果”，展示 ending type、阵营结果、角色结果、单局反馈。", "结算页是本局收束出口；终局证据文件已验证“真相成立”样例。"],
        ],
        [2.0, 5.4, 5.4, 5.0],
    )
    add_image(doc, "player_match_success_3p.png", "图 3 玩家三人匹配成功页")
    add_image(doc, "player_session_3p_after_action.png", "图 4 玩家会话页：输入动作后的画面")
    add_image(doc, "player_settlement_8001.png", "图 5 玩家结算页")

    h1(doc, "五、项目演示流程 C：管理端可选补充")
    table(
        doc,
        ["场景", "点击", "预期画面", "适用时机"],
        [
            ["审核队列", "使用 root/admin 账号进入管理侧审核队列。", "展示待审核剧本列表，可打开审核详情。", "老师问平台治理、内容审核时展示。"],
            ["风险事件", "进入风险事件页或会话详情页。", "展示会话阶段、风险摘要和最近事件。", "老师问 AI 风险、内容安全时展示。"],
            ["权限说明", "回到平台首页，说明普通玩家不显示审核入口。", "入口随权限变化。", "老师问角色权限时展示。"],
        ],
        [2.5, 4.5, 5.5, 4.5],
    )

    h1(doc, "六、演示故障回退")
    bullet(doc, "AI 生成慢：直接展示 PPT 第 5 页和 creator_plot.png，说明候选生成流程，不等待接口完成。")
    bullet(doc, "匹配房间号与截图不同：说明房间号由系统生成，现场重跑会递增，不影响同房间逻辑。")
    bullet(doc, "结算数据与截图不同：优先打开已验证会话的结算页，或引用 output/lamp-contract-ending-evidence-result.json。")
    bullet(doc, "服务未启动：先启动 Redis、Spring Boot 7100、Web 7200、AI 8001；如果时间不足，用 PPT 和截图完成演示。")

    h1(doc, "七、截图素材索引")
    table(
        doc,
        ["文件", "用途"],
        [
            ["output/run-logs/defense-demo/creator_scripts.png", "创作台剧本列表。"],
            ["output/run-logs/defense-demo/creator_version_overview.png", "版本总览、完成度与发布状态。"],
            ["output/run-logs/defense-demo/creator_roles.png", "角色删除、AI 补全、底部添加按钮。"],
            ["output/run-logs/defense-demo/creator_plot.png", "AI 辅助剧情、节点与分支编辑。"],
            ["output/run-logs/defense-demo/player_lobby.png", "玩家大厅。"],
            ["output/run-logs/defense-demo/player_match_success_3p.png", "三人匹配成功。"],
            ["output/run-logs/defense-demo/player_session_3p_after_action.png", "局内会话、轻场景、NPC 与线索。"],
            ["output/run-logs/defense-demo/player_settlement_8001.png", "结算页。"],
        ],
        [8.0, 8.8],
    )

    path = OUT / "沉浸式国风剧本杀平台-演示流程剧本.docx"
    doc.save(path)
    return path


def build_qa_doc():
    doc = Document()
    configure(doc)
    title(doc, "沉浸式国风剧本杀平台答辩模拟问答", "按随机提问准备：先结论，再证据，最后边界")
    h1(doc, "一、答题原则")
    bullet(doc, "先给一句结论，再说明系统如何实现，最后引用测试或截图证据。")
    bullet(doc, "遇到未完成项，不回避：说明当前状态、为什么没写成已完成、下一步怎么做。")
    bullet(doc, "不要把兴趣标签/游戏偏好分池讲成当前匹配机制；当前匹配池按 scriptId 聚合。")
    bullet(doc, "不要把 Three.js 轻场景讲成完整高拟真 3D 空间。")
    bullet(doc, "不要把 AI p95 低延迟目标讲成已经达标；当前 p95 约 10.20s。")

    h1(doc, "二、模拟问答")
    rows = [
        ["你的项目核心创新点是什么？", "把剧本创作、多人匹配、AI NPC 互动和结算反馈串成一个可演示闭环。创新点不在单个页面，而在结构化剧本资产、受约束 AI 回复和多人会话状态的组合实现。", "PPT 2-8；截图与 JSON 证据。"],
        ["为什么要拆 FastAPI AI 服务，而不是都写在 Spring Boot？", "AI 模型适配、记忆检索、一致性校验和后续向量库切换变化频繁，拆成 FastAPI 可以降低 Java 业务服务耦合，也便于独立测试和替换模型提供方。", "triflow-ai-service；output/larp-ai-response-budget-result.json。"],
        ["AI 幻觉怎么控制？", "前端不直接调用模型，后端把脚本、阶段、角色、线索和历史记忆整理成结构化上下文，AI 服务生成回复后再进行一致性和风险标记；隐藏线索不提前泄露。", "功能文档 AI 服务章节。"],
        ["匹配算法是什么？", "当前采用匹配票据 + 轮询状态 + 按 scriptId 聚合候选玩家。人数凑齐后生成房间与会话，分配唯一角色。兴趣标签和游戏偏好分池已按反馈回退。", "player_match_success_3p.png；night-watch-four-player-smoke-result.json。"],
        ["为什么不用 WebSocket？", "MVP 阶段优先稳定可演示，匹配用轮询、动作提交用 HTTP，状态变化由接口读回。WebSocket 更适合后续做实时多人同步和推送优化。", "玩家链路演示。"],
        ["Redis 起什么作用？", "主要用于匹配队列和临时状态缓存，降低多人匹配轮询对数据库的压力；长期剧本资产和会话结果仍在 MySQL。", "架构页。"],
        ["MySQL 里有哪些关键实体？", "剧本、剧本版本、角色、剧情节点、剧情分支、线索、匹配票据、房间、会话、时间线、结算、审核记录和风险事件。", "功能详细说明文档的数据模型章节。"],
        ["如何证明多人同局？", "三人《灯影旧契》截图显示 3/3 和同房间；四人《夜巡血簿》smoke 证据显示 4 名玩家同一 roomId/sessionId 且 uniqueRoleCount=4。", "player_match_success_3p.png；night-watch-four-player-smoke-result.json。"],
        ["游戏是否真正结束？", "UI 有“查看结算页”作为单局收束出口；终局证据文件验证了 endingType=真相成立、阵营胜负和角色结果。边界是 runtime currentStageId 保持 stage-confrontation，不写成已跳到 node-ending。", "lamp-contract-ending-evidence-result.json。"],
        ["Three.js 做到了什么程度？", "当前是基础轻场景：在会话页展示场景窗口、NPC 点位、线索点位和当前阶段。不是高拟真 3D 空间。", "player_session_3p_after_action.png；three-scene summary。"],
        ["TTS 怎么实现？", "页面调用 Web Speech API 完成朗读相关动作，用于增强沉浸感。当前只能说 API 调用已验证，人工听音和录屏仍建议补充。", "browser-lamp-contract-tts summary。"],
        ["AI 响应性能达标了吗？", "没有完全达标。AI Service 三个样本 p50 约 2811ms、p95 约 10200ms，说明链路可观测但低延迟仍需优化。", "larp-ai-response-budget-result.json。"],
        ["你的测试覆盖哪些？", "Web LARP 主链路 63 项通过；Java LARP 业务 38 项通过；另有 Playwright 截图、三人/四人样例、Three.js、TTS 和 AI 预算证据。", "PPT 8。"],
        ["角色删除为什么重要？", "创作者维护角色时不仅要新增，也要能删除错误角色。当前每个角色卡有删除按钮，并有确认框；添加玩家角色和 AI NPC 按钮放在底部，符合长表单编辑习惯。", "creator_roles.png；version-roles/index.vue。"],
        ["发布审核做了什么？", "创作者提交发布申请后，管理端可在审核队列和详情中处理；风险事件与会话详情为治理链路提供基础入口。", "功能详细说明文档管理端章节。"],
        ["你如何处理权限？", "平台按角色/权限展示入口，普通玩家不显示治理/审核卡；管理入口需要对应权限。AI 内部接口也有服务间鉴权边界。", "交接提示词中的前端体验修正。"],
        ["为什么不接图片生成模型？", "当前最低实现方案不需要图片生成，接入会引入算力、版权、风格一致性和响应延迟问题。论文中不写已接入文生图，作为后续扩展更稳妥。", "实现边界。"],
        ["如果老师要求现场新建剧本怎么办？", "可以演示“AI 辅助主档”生成候选并采纳到表单，但不建议现场把它作为主线保存；主线仍用已验证《灯影旧契》。", "演示流程剧本 A。"],
        ["为什么说是国风？", "剧本样例、角色口吻、线索名称、场景呈现围绕旧契、账册、祠堂、灯影巷等国风叙事元素；系统层面提供创作者结构化维护这些元素的能力。", "截图和样例剧本。"],
        ["后续怎么优化？", "补 5-8 人匹配样本、正式并发压测、真实 Milvus 联调、AI 回复首字时间优化、WebSocket 推送、录屏和小样本用户反馈。", "PPT 9。"],
        ["论文里哪些话不能写？", "不能写全部 4-8 人稳定达标、不能写标签偏好智能匹配已完成、不能写高拟真 3D 空间、不能写 p95 小于 2 秒、不能写 K8s 和生产级 Milvus 已完成。", "边界清单。"],
    ]
    table(doc, ["老师可能问", "建议回答", "证据/提示"], rows, [4.6, 8.7, 4.2])

    h1(doc, "三、现场答题模板")
    para(doc, "模板 1：这个问题我分实现和边界两部分回答。实现上，系统已经……；证据是……；边界上，目前还不能说……，后续我会……。")
    para(doc, "模板 2：如果从业务流程看，它解决的是……；如果从技术实现看，它依赖……；如果从测试证据看，我这里有……。")
    para(doc, "模板 3：这个功能我保留了 MVP 口径。答辩中可以演示……，但生产级仍需要……。")

    path = OUT / "沉浸式国风剧本杀平台-答辩模拟问答.docx"
    doc.save(path)
    return path


def build_function_doc():
    doc = Document()
    configure(doc)
    title(doc, "沉浸式国风剧本杀平台功能详细说明文档", "基于论文、当前项目实现和 2026-05-07 Playwright 截图整理")

    h1(doc, "一、总体说明")
    para(doc, "本项目围绕国风剧本杀的线上化场景，提供创作者工作台、玩家组局会话、管理治理和 AI 服务四类能力。当前定位为毕业设计 MVP-ready：可以支撑答辩演示和论文实现章节，但不等同于生产级上线系统。")
    table(
        doc,
        ["角色", "主要入口", "核心任务"],
        [
            ["创作者", "/creator/scripts、/creator/script-versions/:versionId/*", "维护剧本主档、角色、剧情节点、分支、线索和发布申请。"],
            ["玩家", "/player/lobby、/player/scripts/:scriptId、/player/matching/:ticketId、/player/sessions/:sessionId", "浏览剧本、按剧本匹配、进入房间、提交动作、查看结算。"],
            ["管理端", "/admin/review-queue、/admin/risk-events、/admin/sessions/:sessionId", "审核剧本、查看风险事件、查看会话详情。"],
            ["AI 服务", "FastAPI internal endpoints", "创作候选、NPC 回复、记忆写入、一致性校验、向量库适配。"],
        ],
        [3.0, 6.2, 7.8],
    )

    h1(doc, "二、创作者端功能")
    table(
        doc,
        ["页面/模块", "路由", "主要功能", "当前状态"],
        [
            ["剧本列表", "/creator/scripts", "查看剧本列表、搜索、进入详情和新建入口。", "已可演示。"],
            ["剧本创建", "/creator/scripts/new", "输入题材、世界观、人数、时长；点击“AI 辅助主档”生成候选并采纳到表单。", "已实现页内 AI 候选模式。"],
            ["剧本总览", "/creator/scripts/:scriptId", "展示主档信息、版本列表和进入版本工作台。", "已可演示。"],
            ["版本总览", "/creator/script-versions/:versionId/overview", "展示完成度、剧情节点数、主干分支数、发布状态和保存读回结果。", "《灯影旧契》截图显示 100%、4 节点、4 分支、RELEASED。"],
            ["角色设定", "/creator/script-versions/:versionId/roles", "维护玩家角色与 AI NPC；支持“AI 补全此角色”；支持删除角色确认；底部添加玩家角色/AI NPC。", "已按反馈完成 UX 优化。"],
            ["剧情编排", "/creator/script-versions/:versionId/plot", "可视化节点画布、节点摘要、触发规则、分支列表；“AI 辅助剧情”生成候选节点/分支。", "已可演示；独立 AI 辅助页已封存，主流程转为页内工具。"],
            ["线索定义", "/creator/script-versions/:versionId/clues", "维护线索标题、状态、揭示阶段、可见性和 AI 辅助线索候选。", "已可演示。"],
            ["发布申请", "/creator/script-versions/:versionId/release", "提交发布申请，展示完整性检查和发布状态。", "已可演示。"],
        ],
        [3.0, 5.0, 6.4, 3.2],
    )

    h1(doc, "三、玩家端功能")
    table(
        doc,
        ["页面/模块", "路由", "主要功能", "当前状态"],
        [
            ["玩家大厅", "/player/lobby", "浏览可匹配剧本，进入剧本详情。", "已取证。"],
            ["剧本详情", "/player/scripts/:scriptId", "展示剧本简介、人数、题材和匹配入口。", "已取证。"],
            ["匹配页", "/player/matching/:ticketId", "轮询票据状态；显示当前人数、房间号、接受/拒绝提示。", "三人《灯影旧契》、四人《夜巡血簿》已有证据。"],
            ["房间/开场", "opening context", "读取开场叙事、角色分配和 NPC 提示。", "主链路可演示。"],
            ["会话页", "/player/sessions/:sessionId", "聊天气泡、行动类型（说话/调查/使用线索）、TTS、Three.js 轻场景、NPC 和线索侧栏。", "已取证。"],
            ["结算页", "/player/sessions/:sessionId/settlement", "展示 ending type、阵营结果、角色结果、玩家反馈维度。", "已有 UI 截图和终局 JSON 证据。"],
        ],
        [3.0, 5.0, 6.4, 3.2],
    )
    para(doc, "匹配机制说明：当前匹配池按 scriptId 聚合，不再按兴趣标签或游戏偏好分池；这不是回退多人匹配能力，三人同局、共享房间和四人样例局仍保留。")

    h1(doc, "四、管理端功能")
    table(
        doc,
        ["模块", "功能", "说明"],
        [
            ["审核队列", "读取待审核剧本并进入审核详情。", "支撑创作者发布后的治理流程。"],
            ["审核详情", "查看剧本内容并提交审核决策。", "用于说明平台不是只面向玩家，也考虑内容治理。"],
            ["风险事件", "查看游戏中产生的风险事件列表。", "与 AI 风险和内容安全问答相关。"],
            ["会话详情", "查看当前阶段、风险摘要和最近事件。", "用于后台追踪和问题定位。"],
        ],
        [3.0, 6.0, 7.4],
    )

    h1(doc, "五、AI 服务功能")
    table(
        doc,
        ["能力", "实现说明", "边界"],
        [
            ["创作辅助", "主档、角色、剧情、线索页面内生成候选，创作者手动采纳。", "不自动覆盖已有资产，不写成全自动生成完整剧本。"],
            ["NPC 回复", "根据会话阶段、角色设定、线索和历史动作生成回复。", "当前响应预算可观测，但 p95 未达 2 秒目标。"],
            ["记忆写入", "把关键动作与剧情摘要写入记忆服务，供后续回复引用。", "本地演示可用，生产级长期记忆治理仍待扩展。"],
            ["一致性校验", "对回复进行风险与剧情一致性约束，降低剧透和幻觉。", "知识图谱级国风文化校验仍是后续增强。"],
            ["向量库适配", "默认 InMemoryVectorStore；已有 Milvus adapter，可通过配置切换。", "真实 Milvus 生产联调不能写成已完成。"],
        ],
        [3.2, 7.5, 6.0],
    )

    h1(doc, "六、核心 API 概览")
    table(
        doc,
        ["类别", "接口示例", "用途"],
        [
            ["创作者", "GET /larp/creator/scripts", "剧本列表。"],
            ["创作者", "POST /larp/creator/scripts", "创建剧本主档。"],
            ["创作者", "GET /larp/creator/script-versions/:id/workspace", "版本工作台总览。"],
            ["创作者", "POST /larp/creator/script-versions/:id/roles", "保存角色设定。"],
            ["创作者", "POST /larp/creator/script-versions/:id/plot", "保存剧情图。"],
            ["创作者", "POST /larp/creator/script-versions/:id/clues", "保存线索。"],
            ["玩家", "GET /larp/player/scripts", "大厅剧本列表。"],
            ["玩家", "POST /larp/player/match-tickets", "创建匹配票据。"],
            ["玩家", "GET /larp/player/match-tickets/:id", "轮询匹配状态。"],
            ["玩家", "POST /larp/player/sessions/:id/actions", "提交局内动作。"],
            ["玩家", "GET /larp/player/sessions/:id/settlement", "读取结算结果。"],
            ["管理", "GET /larp/admin/review-queue", "审核队列。"],
            ["管理", "GET /larp/admin/risk-events", "风险事件。"],
            ["AI", "POST /internal/ai/npc/respond", "NPC 回复。"],
            ["AI", "POST /internal/ai/memory/upsert", "记忆写入。"],
        ],
        [2.5, 6.2, 7.5],
    )

    h1(doc, "七、数据模型概览")
    table(
        doc,
        ["实体", "说明"],
        [
            ["Script / ScriptVersion", "剧本主档与版本化草稿，承载题材、世界观、发布状态和版本上下文。"],
            ["RoleDefinition", "玩家角色和 AI NPC，包含公开设定、私有设定、说话风格、目标和禁忌。"],
            ["PlotNode / PlotBranch", "剧情节点与分支，定义幕次、阶段、触发规则和终局路径。"],
            ["ClueDefinition", "线索标题、揭示阶段、可见性和状态。"],
            ["MatchTicket", "匹配票据，记录状态、房间号、会话号、当前人数和确认人数。"],
            ["Room / Session", "玩家同局载体和运行时会话。"],
            ["TimelineEvent", "局内动作、系统事件和阶段推进记录。"],
            ["SessionSettlement", "ending type、阵营结果、角色结果和玩家反馈维度。"],
            ["Review / RiskEvent", "发布审核和风险治理数据。"],
        ],
        [4.0, 12.5],
    )

    h1(doc, "八、验证与实现边界")
    table(
        doc,
        ["验证项", "结果", "边界"],
        [
            ["Web LARP 主链路", "63/63 通过", "覆盖主链路，不等于所有浏览器/所有设备完整兼容。"],
            ["Java LARP 业务测试", "38/38 通过", "覆盖主流程和持久化用例。"],
            ["三人《灯影旧契》", "Playwright 截图取证", "当前现场房间号可能递增。"],
            ["四人《夜巡血簿》", "单次 smoke 4.61s，uniqueRoleCount=4", "不能外推为完整 4-8 人区间稳定达标。"],
            ["AI 回复预算", "p50=2811ms，p95=10200ms", "不能写 2 秒目标达成。"],
            ["Three.js 场景", "canvas 非空像素验证", "只能写基础轻场景。"],
        ],
        [4.6, 5.2, 6.5],
    )

    h1(doc, "九、截图与证据清单")
    table(
        doc,
        ["证据文件", "说明"],
        [
            ["output/run-logs/defense-demo/*.png", "2026-05-07 Playwright 演示过程截图。"],
            ["output/lamp-contract-ending-evidence-result.json", "《灯影旧契》终局/结算证据。"],
            ["output/night-watch-four-player-smoke-result.json", "《夜巡血簿》四人匹配样例。"],
            ["output/larp-ai-response-budget-result.json", "AI Service 回复预算采样。"],
            ["output/browser-lamp-contract-three-scene/three-scene-browser-verification-summary.json", "Three.js 轻场景浏览器验证。"],
        ],
        [8.2, 8.0],
    )

    path = OUT / "沉浸式国风剧本杀平台-功能详细说明文档.docx"
    doc.save(path)
    return path


def build_handoff_prompt():
    text = f"""# 答辩材料交接提示词

你在仓库 `E:\\Users\\86186\\Desktop\\grauduation_code\\triflow-main` 继续协助毕业设计答辩和论文写作。项目题目是《沉浸式国风剧本杀平台的设计与实现》。

请优先使用这些已生成材料：
- PPT：`output/defense-materials/沉浸式国风剧本杀平台-答辩PPT-含讲稿.pptx`
- PPT 预览总览：`output/defense-materials/答辩PPT-预览总览.png`
- 演示流程剧本：`output/defense-materials/沉浸式国风剧本杀平台-演示流程剧本.docx`
- 答辩模拟问答：`output/defense-materials/沉浸式国风剧本杀平台-答辩模拟问答.docx`
- 功能详细说明：`output/defense-materials/沉浸式国风剧本杀平台-功能详细说明文档.docx`

关键事实与边界：
- 当前系统是 MVP-ready，可演示创作者、玩家、管理端和 AI 服务主链路，不写成生产级上线系统。
- 技术栈：Vue 3 + Spring Boot + FastAPI + MySQL + Redis，玩家会话页有 Three.js 基础轻场景。
- 创作者端：版本总览、角色设定、剧情编排、线索定义、发布申请可演示；角色页已有删除角色确认，添加玩家角色/AI NPC 按钮在底部。
- AI 辅助：主档、角色、剧情、线索均是“生成候选 -> 创作者采纳”，不要写成自动生成完整剧本。
- 匹配机制：当前按 scriptId 聚合匹配池，兴趣标签/游戏偏好分池已回退；不要误写成标签偏好智能匹配完成，也不要误写成多人匹配机制被整体回退。
- 玩家证据：三人《灯影旧契》有 Playwright 截图，四人《夜巡血簿》单次 smoke 证据为 4.61s、uniqueRoleCount=4。
- 结算边界：终局证据验证 endingType=真相成立；runtime currentStageId 保持 stage-confrontation，通过 settlementReady/结算页收束，不要写 currentStageId=node-ending。
- 性能边界：AI p50=2811ms、p95=10200ms，不要写 <=2 秒目标已达成。
- Three.js 只能写基础轻场景，不写高拟真完整 3D 空间。
- Milvus 只能写 adapter 和本地 RAG 演示，不写真实生产联调完成。
- 不要写已接入文生图/图片生成模型、Kubernetes、真实用户问卷、A/B 测试或高并发压测。
"""
    path = OUT / "答辩材料交接提示词.md"
    path.write_text(text, encoding="utf-8")
    return path


def main():
    paths = [
        build_demo_script(),
        build_qa_doc(),
        build_function_doc(),
        build_handoff_prompt(),
    ]
    for path in paths:
        print(path)


if __name__ == "__main__":
    main()
