-- =====================================================
-- 沉浸式国风剧本杀平台菜单补丁
-- 用途: 已初始化数据库的环境补充 larp 菜单与角色授权
-- 执行方式: 在当前业务库中手动执行一次
-- =====================================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

DELETE FROM `sys_role_menu`
WHERE `menu_id` BETWEEN 7200 AND 7234;

DELETE FROM `sys_menu`
WHERE `id` BETWEEN 7200 AND 7234;

-- LARP 默认入口不再需要旧 Dashboard 数据分析页作为固定标签。
UPDATE `sys_menu`
SET `is_affix` = 0
WHERE `path` = '/analytics'
  AND `name` = 'Analytics';

INSERT INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `name`, `component`, `redirect`, `permission`, `icon`, `sort`, `visible`, `status`, `is_frame`, `is_cache`, `is_affix`, `remark`, `tenant_id`, `dept_id`, `create_by`, `create_time`, `update_by`, `update_time`, `deleted`) VALUES
(7200, 0, '剧本杀平台', 'M', '/larp', 'LarpPlatform', NULL, '/larp/home', NULL, 'lucide:drama', 26, 1, 1, 0, 0, 0, '沉浸式国风剧本杀平台菜单目录', NULL, NULL, NULL, '2026-03-25 19:10:00', NULL, '2026-03-25 19:10:00', 0),
(7201, 7200, '平台首页', 'C', '/larp/home', 'LarpHome', '/larp/home/index', NULL, 'larp:platform:home', 'lucide:house', 1, 1, 1, 0, 0, 0, '剧本杀平台总览页', NULL, NULL, NULL, '2026-03-25 19:10:00', NULL, '2026-03-25 19:10:00', 0),
(7210, 0, '玩家端', 'M', '/player', 'LarpPlayer', NULL, '/player/lobby', NULL, 'lucide:users-round', 27, 1, 1, 0, 0, 0, '剧本杀玩家端菜单目录', NULL, NULL, NULL, '2026-03-25 19:10:00', NULL, '2026-03-25 19:10:00', 0),
(7211, 7210, '玩家大厅', 'C', '/player/lobby', 'LarpPlayerLobby', '/larp/player/lobby/index', NULL, 'larp:player:lobby', 'lucide:layout-grid', 1, 1, 1, 0, 0, 0, '玩家大厅入口', NULL, NULL, NULL, '2026-03-25 19:10:00', NULL, '2026-03-25 19:10:00', 0),
(7212, 7210, '剧本详情', 'C', '/player/scripts/:scriptId', 'LarpPlayerScriptDetail', '/larp/player/script-detail/index', NULL, 'larp:player:script:detail', NULL, 2, 0, 1, 0, 0, 0, '隐藏菜单，用于剧本详情跳转', NULL, NULL, NULL, '2026-03-25 19:10:00', NULL, '2026-03-25 19:10:00', 0),
(7213, 7210, '匹配页', 'C', '/player/matching/:ticketId', 'LarpPlayerMatching', '/larp/player/matching/index', NULL, 'larp:player:matching', NULL, 3, 0, 1, 0, 0, 0, '隐藏菜单，用于匹配状态页跳转', NULL, NULL, NULL, '2026-03-25 19:10:00', NULL, '2026-03-25 19:10:00', 0),
(7214, 7210, '开局页', 'C', '/player/rooms/:roomId/opening', 'LarpPlayerOpening', '/larp/player/opening/index', NULL, 'larp:player:opening', NULL, 4, 0, 1, 0, 0, 0, '隐藏菜单，用于开局页跳转', NULL, NULL, NULL, '2026-03-25 19:10:00', NULL, '2026-03-25 19:10:00', 0),
(7215, 7210, '剧本房间', 'C', '/player/sessions/:sessionId', 'LarpPlayerSession', '/larp/player/session/index', NULL, 'larp:player:session', NULL, 5, 0, 1, 0, 0, 0, '隐藏菜单，用于剧本房间页跳转', NULL, NULL, NULL, '2026-03-25 19:10:00', NULL, '2026-03-25 19:10:00', 0),
(7216, 7210, '结算页', 'C', '/player/sessions/:sessionId/settlement', 'LarpPlayerSettlement', '/larp/player/settlement/index', NULL, 'larp:player:settlement', NULL, 6, 0, 1, 0, 0, 0, '隐藏菜单，用于结算页跳转', NULL, NULL, NULL, '2026-03-25 19:10:00', NULL, '2026-03-25 19:10:00', 0),
(7220, 0, '创作端', 'M', '/creator', 'LarpCreator', NULL, '/creator/scripts', NULL, 'lucide:scroll-text', 28, 1, 1, 0, 0, 0, '剧本杀创作端菜单目录', NULL, NULL, NULL, '2026-03-25 19:10:00', NULL, '2026-03-25 19:10:00', 0),
(7221, 7220, '创作台', 'C', '/creator/scripts', 'LarpCreatorScripts', '/larp/creator/scripts/index', NULL, 'larp:creator:scripts:list', 'lucide:library-big', 1, 1, 1, 0, 0, 0, '创作台列表页', NULL, NULL, NULL, '2026-03-25 19:10:00', NULL, '2026-03-25 19:10:00', 0),
(7222, 7220, '新建剧本', 'C', '/creator/scripts/new', 'LarpCreatorScriptCreate', '/larp/creator/script-create/index', NULL, 'larp:creator:script:create', NULL, 2, 0, 1, 0, 0, 0, '隐藏菜单，用于新建剧本页跳转', NULL, NULL, NULL, '2026-03-25 19:10:00', NULL, '2026-03-25 19:10:00', 0),
(7223, 7220, '剧本总览', 'C', '/creator/scripts/:scriptId', 'LarpCreatorScriptDetail', '/larp/creator/script-detail/index', NULL, 'larp:creator:script:detail', NULL, 3, 0, 1, 0, 0, 0, '隐藏菜单，用于剧本总览页跳转', NULL, NULL, NULL, '2026-03-25 19:10:00', NULL, '2026-03-25 19:10:00', 0),
(7224, 7220, '版本总览', 'C', '/creator/script-versions/:versionId/overview', 'LarpCreatorVersionOverview', '/larp/creator/version-overview/index', NULL, 'larp:creator:version:overview', NULL, 4, 0, 1, 0, 0, 0, '隐藏菜单，用于版本总览页跳转', NULL, NULL, NULL, '2026-03-25 19:10:00', NULL, '2026-03-25 19:10:00', 0),
(7225, 7220, '角色编辑', 'C', '/creator/script-versions/:versionId/roles', 'LarpCreatorVersionRoles', '/larp/creator/version-roles/index', NULL, 'larp:creator:version:roles', NULL, 5, 0, 1, 0, 0, 0, '隐藏菜单，用于角色编辑页跳转', NULL, NULL, NULL, '2026-03-25 19:10:00', NULL, '2026-03-25 19:10:00', 0),
(7226, 7220, '剧情编排', 'C', '/creator/script-versions/:versionId/plot', 'LarpCreatorVersionPlot', '/larp/creator/version-plot/index', NULL, 'larp:creator:version:plot', NULL, 6, 0, 1, 0, 0, 0, '隐藏菜单，用于剧情编排页跳转', NULL, NULL, NULL, '2026-03-25 19:10:00', NULL, '2026-03-25 19:10:00', 0),
(7227, 7220, '线索编辑', 'C', '/creator/script-versions/:versionId/clues', 'LarpCreatorVersionClues', '/larp/creator/version-clues/index', NULL, 'larp:creator:version:clues', NULL, 7, 0, 1, 0, 0, 0, '隐藏菜单，用于线索编辑页跳转', NULL, NULL, NULL, '2026-03-25 19:10:00', NULL, '2026-03-25 19:10:00', 0),
(7228, 7220, 'AI 辅助', 'C', '/creator/script-versions/:versionId/ai-assist', 'LarpCreatorVersionAiAssist', '/larp/creator/version-ai-assist/index', NULL, 'larp:creator:version:ai-assist', NULL, 8, 0, 1, 0, 0, 0, '隐藏菜单，用于 AI 辅助页跳转', NULL, NULL, NULL, '2026-03-25 19:10:00', NULL, '2026-03-25 19:10:00', 0),
(7229, 7220, '发布申请', 'C', '/creator/script-versions/:versionId/release', 'LarpCreatorVersionRelease', '/larp/creator/version-release/index', NULL, 'larp:creator:version:release', NULL, 9, 0, 1, 0, 0, 0, '隐藏菜单，用于发布申请页跳转', NULL, NULL, NULL, '2026-03-25 19:10:00', NULL, '2026-03-25 19:10:00', 0),
(7230, 0, '治理端', 'M', '/admin', 'LarpAdmin', NULL, '/admin/review-queue', NULL, 'lucide:shield-check', 29, 1, 1, 0, 0, 0, '剧本杀治理端菜单目录', NULL, NULL, NULL, '2026-03-25 19:10:00', NULL, '2026-03-25 19:10:00', 0),
(7231, 7230, '审核队列', 'C', '/admin/review-queue', 'LarpAdminReviewQueue', '/larp/admin/review-queue/index', NULL, 'larp:admin:review-queue:list', 'lucide:list-todo', 1, 1, 1, 0, 0, 0, '治理端审核队列页', NULL, NULL, NULL, '2026-03-25 19:10:00', NULL, '2026-03-25 19:10:00', 0),
(7232, 7230, '审核详情', 'C', '/admin/scripts/:scriptId/review', 'LarpAdminScriptReview', '/larp/admin/script-review/index', NULL, 'larp:admin:script:review', NULL, 2, 0, 1, 0, 0, 0, '隐藏菜单，用于审核详情页跳转', NULL, NULL, NULL, '2026-03-25 19:10:00', NULL, '2026-03-25 19:10:00', 0),
(7233, 7230, '风险事件', 'C', '/admin/risk-events', 'LarpAdminRiskEvents', '/larp/admin/risk-events/index', NULL, 'larp:admin:risk-events:list', 'lucide:triangle-alert', 3, 1, 1, 0, 0, 0, '治理端风险事件页', NULL, NULL, NULL, '2026-03-25 19:10:00', NULL, '2026-03-25 19:10:00', 0),
(7234, 7230, '会话详情', 'C', '/admin/sessions/:sessionId', 'LarpAdminSessionDetail', '/larp/admin/session-detail/index', NULL, 'larp:admin:session:detail', NULL, 4, 0, 1, 0, 0, 0, '隐藏菜单，用于会话详情页跳转', NULL, NULL, NULL, '2026-03-25 19:10:00', NULL, '2026-03-25 19:10:00', 0);

INSERT INTO `sys_role_menu` (`role_id`, `menu_id`, `tenant_id`) VALUES
(2, 7200, NULL),
(2, 7201, NULL),
(2, 7210, NULL),
(2, 7211, NULL),
(2, 7212, NULL),
(2, 7213, NULL),
(2, 7214, NULL),
(2, 7215, NULL),
(2, 7216, NULL),
(2, 7220, NULL),
(2, 7221, NULL),
(2, 7222, NULL),
(2, 7223, NULL),
(2, 7224, NULL),
(2, 7225, NULL),
(2, 7226, NULL),
(2, 7227, NULL),
(2, 7228, NULL),
(2, 7229, NULL),
(2, 7230, NULL),
(2, 7231, NULL),
(2, 7232, NULL),
(2, 7233, NULL),
(2, 7234, NULL),
(1, 7200, NULL),
(1, 7201, NULL),
(1, 7210, NULL),
(1, 7211, NULL),
(1, 7212, NULL),
(1, 7213, NULL),
(1, 7214, NULL),
(1, 7215, NULL),
(1, 7216, NULL),
(1, 7220, NULL),
(1, 7221, NULL),
(1, 7222, NULL),
(1, 7223, NULL),
(1, 7224, NULL),
(1, 7225, NULL),
(1, 7226, NULL),
(1, 7227, NULL),
(1, 7228, NULL),
(1, 7229, NULL),
(1, 7230, NULL),
(1, 7231, NULL),
(1, 7232, NULL),
(1, 7233, NULL),
(1, 7234, NULL),
(3, 7200, NULL),
(3, 7201, NULL),
(3, 7210, NULL),
(3, 7211, NULL),
(3, 7212, NULL),
(3, 7213, NULL),
(3, 7214, NULL),
(3, 7215, NULL),
(3, 7216, NULL),
(3, 7220, NULL),
(3, 7221, NULL),
(3, 7222, NULL),
(3, 7223, NULL),
(3, 7224, NULL),
(3, 7225, NULL),
(3, 7226, NULL),
(3, 7227, NULL),
(3, 7228, NULL),
(3, 7229, NULL);

SET FOREIGN_KEY_CHECKS = 1;
