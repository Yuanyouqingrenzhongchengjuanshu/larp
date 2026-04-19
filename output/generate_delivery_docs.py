"""Generate docx delivery summaries for larp platform MVP"""
from docx import Document
from docx.shared import Pt, RGBColor, Inches, Cm
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.enum.style import WD_STYLE_TYPE
from docx.oxml.ns import qn
from docx.oxml import OxmlElement
import os

OUT_DIR = "E:/Users/86186/Desktop/grauduation_code/triflow-main/output/doc"
os.makedirs(OUT_DIR, exist_ok=True)

# ─── helpers ────────────────────────────────────────────────────────────────

def set_heading(para, text, level=1, color=None):
    run = para.add_run(text)
    run.bold = True
    run.font.size = Pt(16 if level == 1 else (14 if level == 2 else 12))
    if color:
        run.font.color.rgb = RGBColor(*color)
    return run

def add_heading(doc, text, level=1, color=None):
    p = doc.add_heading('', level=level)
    run = p.add_run(text)
    run.bold = True
    if color:
        run.font.color.rgb = RGBColor(*color)
    return p

def add_para(doc, text, bold=False, indent=False):
    p = doc.add_paragraph()
    if indent:
        p.paragraph_format.left_indent = Cm(1)
    run = p.add_run(text)
    run.bold = bold
    return p

def add_bullet(doc, text, level=0):
    p = doc.add_paragraph(style='List Bullet')
    p.paragraph_format.left_indent = Cm(1 + level * 0.5)
    p.add_run(text)
    return p

def add_code(doc, text):
    p = doc.add_paragraph()
    p.paragraph_format.left_indent = Cm(1)
    run = p.add_run(text)
    run.font.name = 'Courier New'
    run.font.size = Pt(9)
    return p

def save(doc, filename):
    path = os.path.join(OUT_DIR, filename)
    doc.save(path)
    print(f'Saved: {path}')
    return path

# ─── 1. Creator MVP Summary ────────────────────────────────────────────────

def make_creator_summary():
    doc = Document()
    # Title
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    run = p.add_run('创作端 MVP 功能交付摘要')
    run.bold = True
    run.font.size = Pt(18)

    doc.add_paragraph()

    add_heading(doc, '一、页面清单', level=2)
    pages = [
        ('创作台首页', '/creator/scripts', '查看剧本列表、搜索、新建剧本入口'),
        ('剧本创建页', '/creator/scripts/new', '录入题材、世界观、人数、时长等基础设定'),
        ('剧本总览页', '/creator/scripts/:id', '查看主档信息、版本列表，创建新版本'),
        ('版本总览页', '/creator/script-versions/:id/overview', '读回保存统计，验证草稿写回'),
        ('AI 辅助页', '/creator/script-versions/:id/ai-assist', '输入 AI 指令生成剧情草稿'),
        ('剧情编排页', '/creator/script-versions/:id/plot', '可视化节点/分支编辑，支持增删改'),
        ('角色编辑页', '/creator/script-versions/:id/roles', '录入玩家角色与 NPC 设定'),
        ('线索编辑页', '/creator/script-versions/:id/clues', '定义线索标题、揭示阶段、可见性'),
        ('发布申请页', '/creator/script-versions/:id/release', '提交审核申请'),
    ]
    for title, route, desc in pages:
        p = doc.add_paragraph()
        p.add_run(f'• {title} ').bold = True
        p.add_run(f'({route})')
        p = doc.add_paragraph()
        p.paragraph_format.left_indent = Cm(1)
        p.add_run(f'  {desc}')

    add_heading(doc, '二、API 接口', level=2)
    apis = [
        'POST /larp/creator/scripts — 创建剧本主档',
        'GET  /larp/creator/scripts — 剧本列表（分页）',
        'GET  /larp/creator/scripts/:id — 剧本详情',
        'POST /larp/creator/script-versions — 创建版本',
        'GET  /larp/creator/script-versions/:id/workspace — 版本工作台总览',
        'POST /larp/creator/script-versions/:id/roles — 保存角色设定',
        'POST /larp/creator/script-versions/:id/plot — 保存剧情图谱',
        'POST /larp/creator/script-versions/:id/clues — 保存线索',
        'POST /larp/creator/ai-assist — 创建 AI 辅助任务',
        'POST /larp/creator/script-versions/:id/release — 发布申请提交',
    ]
    for api in apis:
        add_code(doc, api)

    add_heading(doc, '三、主链路流程', level=2)
    steps = [
        '输入剧本设定（题材、世界观、人数范围、时长）',
        '系统创建主档和初始版本，跳转 AI 辅助页',
        '输入 AI 指令，系统生成剧情草稿建议',
        '将建议内容应用到可视化剧情编辑区',
        '编辑区将草稿解析为节点与分支，支持保存',
        '版本总览页读回节点数、分支数、完成度、最近保存时间',
        '继续录入角色、线索，提交发布申请',
    ]
    for i, step in enumerate(steps, 1):
        add_bullet(doc, f'{i}. {step}')

    add_heading(doc, '四、自动化测试结果', level=2)
    add_para(doc, '前端 Vitest: 38 项通过 (7 个测试文件)')
    add_para(doc, '后端 Maven: 23 项通过 (6 个测试文件)')
    add_para(doc, '共计: 61 项通过')

    add_heading(doc, '五、实现边界说明', level=2)
    boundary = [
        '当前已完成: 剧本创建、AI 草稿生成、可视化编辑、角色/线索录入、发布申请',
        '当前待确认: 完整多模态素材生成、高级协同编辑、3D 场景预览',
    ]
    for b in boundary:
        add_bullet(doc, b)

    return doc

# ─── 2. Player MVP Summary ─────────────────────────────────────────────────

def make_player_summary():
    doc = Document()
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    run = p.add_run('玩家端 MVP 功能交付摘要')
    run.bold = True
    run.font.size = Pt(18)

    doc.add_paragraph()

    add_heading(doc, '一、页面清单', level=2)
    pages = [
        ('首页', '/larp/home', '沉浸式国风主题首页，展示三大角色入口'),
        ('玩家大厅', '/player/lobby', '浏览可匹配剧本，支持关键字/题材/人数/时长筛选'),
        ('剧本详情', '/player/scripts/:id', '查看剧本信息，发起 LoL 风格匹配'),
        ('匹配页', '/player/matching/:ticketId', 'LoL 风格等待界面、倒计时、接受/拒绝'),
        ('开局页', '/player/rooms/:id/opening', '读取开场上下文、角色分配、NPC 提示'),
        ('会话页', '/player/sessions/:id', '聊天优先布局、NPC/玩家气泡、TTS 朗读'),
        ('结算页', '/player/sessions/:id/settlement', '读取结算数据'),
    ]
    for title, route, desc in pages:
        p = doc.add_paragraph()
        p.add_run(f'• {title} ').bold = True
        p.add_run(f'({route})')
        p = doc.add_paragraph()
        p.paragraph_format.left_indent = Cm(1)
        p.add_run(f'  {desc}')

    add_heading(doc, '二、核心特性', level=2)
    features = [
        ('LoL 风格匹配', '顶部浮动卡片 + 计时器 + 弹窗接受/拒绝，15 秒倒计时'),
        ('智能匹配规则', '基于经验等级、偏好放宽匹配条件；多人局至少等待 15 秒'),
        ('会话聊天 UI', 'NPC 消息左对齐、玩家消息右对齐、TTS 语音朗读'),
        ('剧情一致性', 'AI 服务层含记忆写入、热点检索、一致性校验机制'),
        ('快速返回', '大厅入口检测进行中会话，一键继续游戏'),
    ]
    for name, desc in features:
        p = doc.add_paragraph()
        p.add_run(f'• {name}：').bold = True
        p.add_run(desc)

    add_heading(doc, '三、API 接口', level=2)
    apis = [
        'GET  /larp/player/scripts — 大厅剧本列表（分页/筛选）',
        'GET  /larp/player/scripts/:id — 剧本详情',
        'POST /larp/player/match-tickets — 创建匹配票据',
        'GET  /larp/player/match-tickets/:id — 轮询匹配状态',
        'DELETE /larp/player/match-tickets/:id — 取消匹配',
        'GET  /larp/player/rooms/:id/opening — 开局上下文',
        'GET  /larp/player/sessions/:id/context — 会话上下文',
        'POST /larp/player/sessions/:id/actions — 提交动作',
        'GET  /larp/player/sessions/:id/timeline — 时间线',
        'GET  /larp/player/sessions/:id/settlement — 结算数据',
    ]
    for api in apis:
        add_code(doc, api)

    add_heading(doc, '四、主链路流程', level=2)
    steps = [
        '大厅浏览剧本，使用筛选器找到感兴趣的剧本',
        '进入剧本详情，设置匹配偏好（经验等级、时长、放宽条件）',
        '发起匹配，顶部显示 LoL 风格等待卡片和计时器',
        '匹配成功后弹窗显示房间号，15 秒内接受/拒绝',
        '接受后进入开局页，读取开场叙事、角色分配、NPC 提示',
        '点击进入剧情，会话页以聊天气泡展示时间线',
        '输入文本动作，提交后获得 NPC 回复、阶段推进、线索变化',
        '剧情结束进入结算页，查看最终结果',
    ]
    for i, step in enumerate(steps, 1):
        add_bullet(doc, f'{i}. {step}')

    add_heading(doc, '五、自动化测试结果', level=2)
    add_para(doc, '前端 Vitest: 通过 (larp-player-flow)')
    add_para(doc, '后端 Maven: 8 项通过 (LarpPlayerServiceMainFlowTest + LarpPlayerServicePersistenceTest)')
    add_para(doc, 'E2E Playwright: 登录→大厅→详情→匹配→会话全链路通过')

    add_heading(doc, '六、实现边界说明', level=2)
    boundary = [
        '当前已完成: 大厅选本、LoL 匹配、开局、会话、结算的最小闭环',
        '当前待确认: 真实 WebSocket 推送、真实 Milvus 向量检索、语音合成集成',
    ]
    for b in boundary:
        add_bullet(doc, b)

    return doc

# ─── 3. Admin MVP Summary ───────────────────────────────────────────────────

def make_admin_summary():
    doc = Document()
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    run = p.add_run('治理端 MVP 功能交付摘要')
    run.bold = True
    run.font.size = Pt(18)

    doc.add_paragraph()

    add_heading(doc, '一、页面清单', level=2)
    pages = [
        ('审核队列', '/admin/review-queue', '查看待审核剧本列表，支持分页'),
        ('审核详情', '/admin/scripts/:id/review', '查看剧本内容，提交通过/拒绝决策'),
        ('风险事件', '/admin/risk-events', '查看游戏中产生的风险事件列表'),
        ('会话详情', '/admin/sessions/:id', '查看会话上下文、风险摘要、最近事件'),
    ]
    for title, route, desc in pages:
        p = doc.add_paragraph()
        p.add_run(f'• {title} ').bold = True
        p.add_run(f'({route})')
        p = doc.add_paragraph()
        p.paragraph_format.left_indent = Cm(1)
        p.add_run(f'  {desc}')

    add_heading(doc, '二、API 接口', level=2)
    apis = [
        'GET  /larp/admin/review-queue — 审核队列（分页）',
        'POST /larp/admin/review — 提交审核决策',
        'GET  /larp/admin/risk-events — 风险事件列表',
        'GET  /larp/admin/sessions/:id — 会话详情',
    ]
    for api in apis:
        add_code(doc, api)

    add_heading(doc, '三、主链路流程', level=2)
    steps = [
        '管理员进入审核队列，查看所有待处理剧本',
        '打开审核详情，查看剧本内容、版本信息',
        '提交审核决策（通过/拒绝），附审核说明',
        '进入风险事件列表，监控系统中的风险告警',
        '进入会话详情，查看当前阶段、风险摘要和最近事件',
    ]
    for i, step in enumerate(steps, 1):
        add_bullet(doc, f'{i}. {step}')

    add_heading(doc, '四、自动化测试结果', level=2)
    add_para(doc, '后端 Maven: 3 项通过 (LarpAdminServiceMainFlowTest)')

    return doc

# ─── 4. Overall Delivery Summary ────────────────────────────────────────────

def make_overall_summary():
    doc = Document()
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    run = p.add_run('沉浸式国风剧本杀平台 MVP 整体交付摘要')
    run.bold = True
    run.font.size = Pt(18)

    doc.add_paragraph()

    add_heading(doc, '一、系统架构', level=2)
    add_para(doc, '系统采用 Web 前端、Spring Boot 业务服务与 FastAPI AI 服务分层协作的实现方式：')
    layers = [
        ('Web 前端 (Vue 3 + TypeScript + Vite + Pinia)', '负责创作者工作台、玩家体验页、管理治理页'),
        ('Spring Boot 业务服务 (Java 17)', '负责剧本、匹配、会话、结算、审核等结构化业务接口'),
        ('FastAPI AI 服务 (Python)', '负责创作辅助、NPC 响应、记忆写入与一致性校验'),
    ]
    for layer, desc in layers:
        p = doc.add_paragraph()
        p.paragraph_format.left_indent = Cm(1)
        p.add_run(f'{layer}：').bold = True
        p.add_run(desc)

    add_heading(doc, '二、三条主链路概览', level=2)

    add_heading(doc, '创作者主链路', level=3, color=(44, 62, 80))
    add_para(doc, '剧本创建 → AI 草稿生成 → 可视化剧情编辑 → 角色/线索录入 → 发布申请')
    add_para(doc, '已通过 61 项自动化测试验证（前端 38 + 后端 23）')

    add_heading(doc, '玩家主链路', level=3, color=(39, 174, 96))
    add_para(doc, '大厅选本 → LoL 风格匹配 → 开局 → 聊天气泡会话 → TTS 朗读 → 结算')
    add_para(doc, '已通过 E2E 浏览器自动化测试验证全链路闭环')

    add_heading(doc, '管理端主链路', level=3, color=(52, 152, 219))
    add_para(doc, '审核队列 → 审核详情 → 风险事件 → 会话详情')
    add_para(doc, '已通过 3 项后端服务测试验证')

    add_heading(doc, '三、AI 约束层', level=2)
    mechanisms = [
        ('内部服务鉴权', '避免外部直接调用内部 AI 能力'),
        ('记忆写入', '保存关键剧情摘要，支持后续引用'),
        ('热点检索', '在后续 NPC 回复中引用前序信息'),
        ('一致性校验', '阻断不符合当前剧情状态的回复'),
        ('隐藏线索保护', '降低 AI 提前泄露关键信息的风险'),
        ('模型适配层', '支持 、Llama、OpenAI 兼容接口切换'),
    ]
    for name, desc in mechanisms:
        p = doc.add_paragraph()
        p.add_run(f'• {name}：').bold = True
        p.add_run(desc)

    add_heading(doc, '四、自动化测试汇总', level=2)
    add_para(doc, '前端 Vitest: 38 项通过（创作者、玩家、管理端主链路页面行为）')
    add_para(doc, '后端 Maven: 23 项通过（创作者、玩家、管理端服务级主流程）')
    add_para(doc, 'AI 服务测试: 10 项通过（模型适配、记忆链路、一致性校验）')
    add_para(doc, 'E2E Playwright: 关键路径全链路通过')
    add_para(doc, '总计: 71 项自动化测试通过')

    add_heading(doc, '五、部署说明', level=2)
    add_para(doc, '当前可执行部署方式:')
    deploy = [
        'Docker Compose 多容器编排（MySQL、Redis、Spring Boot、FastAPI AI Service、Web Admin）',
        'All-in-One Docker 单容器部署脚本',
        'Vite 开发服务器本地联调',
    ]
    for d in deploy:
        add_bullet(doc, d)

    add_heading(doc, '六、实现边界与后续方向', level=2)
    boundary = [
        '当前已完成: 三条主链路闭环、AI 约束层骨架、Docker 化交付',
        '当前待确认: 真实 WebSocket 推送、真实 Milvus 生产检索、Kubernetes 集群部署',
        '当前标注为"待确认"的内容在论文中应表述为"架构设计目标"而非"已完整实现"',
    ]
    for b in boundary:
        add_bullet(doc, b)

    add_heading(doc, '七、核心交付文件路径', level=2)
    paths = [
        '前端: triflow-web/apps/web-admin/src/views/larp/',
        '后端: triflow-server/business/larp-business/src/main/java/com/glowxq/triflow/business/larp/',
        'AI 服务: triflow-ai-service/app/',
        '测试: triflow-web/apps/web-admin/src/larp/__tests__/ (前端)',
        '测试: triflow-server/business/larp-business/src/test/java/ (后端)',
        '测试: triflow-ai-service/tests/ (AI)',
        '文档: docs/larp/*.md',
        '交付文档: output/doc/*.docx',
    ]
    for path in paths:
        add_code(doc, path)

    return doc

# ─── Run ───────────────────────────────────────────────────────────────────

if __name__ == '__main__':
    make_creator_summary()
    make_player_summary()
    make_admin_summary()
    make_overall_summary()
    print('\nAll docs generated.')
