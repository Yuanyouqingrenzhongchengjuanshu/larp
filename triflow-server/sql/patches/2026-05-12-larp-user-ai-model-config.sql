-- 用户自定义 AI 模型配置
CREATE TABLE IF NOT EXISTS `larp_ai_model_config` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `display_name` varchar(80) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '配置名称',
  `provider` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '提供商代码',
  `base_url` varchar(500) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'OpenAI 兼容接口地址',
  `api_key` varchar(500) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'API Key',
  `model_name` varchar(120) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '模型名称',
  `temperature` decimal(4,2) DEFAULT '0.20' COMMENT '温度参数',
  `timeout_seconds` int DEFAULT '60' COMMENT '超时时间（秒）',
  `enabled` tinyint(1) NOT NULL DEFAULT '1' COMMENT '是否启用',
  `default_flag` tinyint(1) NOT NULL DEFAULT '0' COMMENT '是否为当前用户默认模型',
  `tenant_id` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '租户ID',
  `dept_id` bigint DEFAULT NULL COMMENT '数据权限部门ID',
  `create_by` bigint DEFAULT NULL COMMENT '创建者ID',
  `update_by` bigint DEFAULT NULL COMMENT '更新者ID',
  `deleted` tinyint DEFAULT '0' COMMENT '逻辑删除（0:正常, 1:已删除）',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_larp_ai_model_config_user` (`user_id`),
  KEY `idx_larp_ai_model_config_user_default` (`user_id`,`default_flag`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户 AI 模型配置表';
