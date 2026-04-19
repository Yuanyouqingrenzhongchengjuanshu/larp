SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

CREATE TABLE IF NOT EXISTS `script` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `title` varchar(120) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '剧本标题',
  `theme` varchar(80) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '题材标签',
  `world_type` varchar(80) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '世界观',
  `summary` text COLLATE utf8mb4_unicode_ci COMMENT '故事设定摘要',
  `player_count_min` int DEFAULT NULL COMMENT '最少人数',
  `player_count_max` int DEFAULT NULL COMMENT '最多人数',
  `expected_duration_minutes` int DEFAULT NULL COMMENT '预期时长(分钟)',
  `status` tinyint DEFAULT '0' COMMENT '内部状态',
  `publish_status` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT 'DRAFT' COMMENT '发布状态',
  `creator_id` bigint DEFAULT NULL COMMENT '创作者ID',
  `current_version_id` bigint DEFAULT NULL COMMENT '当前可编辑版本ID',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_publish_status` (`publish_status`),
  KEY `idx_update_time` (`update_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='剧本主档表';

CREATE TABLE IF NOT EXISTS `script_version` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `script_id` bigint NOT NULL COMMENT '剧本ID',
  `version_no` int NOT NULL COMMENT '版本号',
  `status` tinyint DEFAULT '0' COMMENT '内部状态',
  `release_status` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT 'DRAFT' COMMENT '发布流程状态',
  `release_note` text COLLATE utf8mb4_unicode_ci COMMENT '发布说明',
  `matching_requested` tinyint(1) DEFAULT '0' COMMENT '审核后是否进入匹配',
  `source_version_id` bigint DEFAULT NULL COMMENT '复制来源版本ID',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_script_version` (`script_id`,`version_no`),
  KEY `idx_release_status` (`release_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='剧本版本表';

CREATE TABLE IF NOT EXISTS `script_role` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `script_version_id` bigint NOT NULL COMMENT '剧本版本ID',
  `role_code` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '角色编码',
  `role_name` varchar(80) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '角色名',
  `role_type` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '角色类型',
  `npc_enabled` tinyint(1) DEFAULT '0' COMMENT '是否AI NPC',
  `public_setting` text COLLATE utf8mb4_unicode_ci COMMENT '公开设定',
  `private_setting` text COLLATE utf8mb4_unicode_ci COMMENT '隐藏设定',
  `speaking_style` varchar(120) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '说话风格',
  `goals_json` text COLLATE utf8mb4_unicode_ci COMMENT '目标集合',
  `taboos_json` text COLLATE utf8mb4_unicode_ci COMMENT '禁忌集合',
  `initial_persona` text COLLATE utf8mb4_unicode_ci COMMENT '初始人格摘要',
  `visibility_scope` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '可见范围',
  PRIMARY KEY (`id`),
  KEY `idx_role_version` (`script_version_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='剧本角色定义表';

CREATE TABLE IF NOT EXISTS `plot_node` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `script_version_id` bigint NOT NULL COMMENT '剧本版本ID',
  `node_code` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '节点编码',
  `node_title` varchar(120) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '节点标题',
  `node_type` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '节点类型',
  `sort` int DEFAULT NULL COMMENT '排序',
  `stage_order` int DEFAULT NULL COMMENT '幕次顺序',
  `summary` text COLLATE utf8mb4_unicode_ci COMMENT '节点摘要',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_plot_node_code` (`script_version_id`,`node_code`),
  KEY `idx_plot_node_sort` (`script_version_id`,`stage_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='剧情节点表';

CREATE TABLE IF NOT EXISTS `plot_branch` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `script_version_id` bigint NOT NULL COMMENT '剧本版本ID',
  `from_node_id` bigint DEFAULT NULL COMMENT '起始节点ID(预留)',
  `from_node_code` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '起始节点编码',
  `to_node_code` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '目标节点编码',
  `branch_code` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '分支编码',
  `branch_title` varchar(120) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '分支标题',
  `trigger_rule` text COLLATE utf8mb4_unicode_ci COMMENT '触发规则',
  `branch_status` tinyint DEFAULT '0' COMMENT '分支状态',
  `locked_at` datetime DEFAULT NULL COMMENT '锁定时间',
  PRIMARY KEY (`id`),
  KEY `idx_plot_branch_version` (`script_version_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='剧情分支表';

CREATE TABLE IF NOT EXISTS `plot_clue` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `script_version_id` bigint NOT NULL COMMENT '剧本版本ID',
  `node_id` bigint DEFAULT NULL COMMENT '节点ID(预留)',
  `reveal_stage_code` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '揭示阶段编码',
  `clue_code` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '线索编码',
  `clue_title` varchar(120) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '线索标题',
  `visibility_scope` text COLLATE utf8mb4_unicode_ci COMMENT '可见规则',
  `verify_rule` text COLLATE utf8mb4_unicode_ci COMMENT '验证规则',
  `clue_status` tinyint DEFAULT '0' COMMENT '线索状态',
  PRIMARY KEY (`id`),
  KEY `idx_plot_clue_version` (`script_version_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='剧情线索表';

SET FOREIGN_KEY_CHECKS = 1;
