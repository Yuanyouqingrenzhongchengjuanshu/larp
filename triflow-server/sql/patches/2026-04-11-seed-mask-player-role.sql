SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

INSERT INTO `sys_user` (
  `id`, `username`, `password`, `password_set`, `nickname`, `real_name`, `avatar`, `email`, `phone`,
  `gender`, `status`, `home_path`, `remark`, `introduction`, `tenant_id`, `dept_id`, `data_scope`,
  `create_by`, `create_time`, `update_by`, `update_time`, `deleted`, `points`, `frozen_points`, `reward_points`
)
SELECT
  4, 'mask', '$2a$10$ADwBAjEg4peTpiSdft9NxOwQr.jhOeADsAl6pnEtnao20xJ9qUmUW', 1, 'Mask', 'Mask Chen',
  'https://api.dicebear.com/9.x/bottts-neutral/svg?seed=mask', 'mask@triflow.com', '13800000004',
  1, 1, '/larp/home', '普通用户账号', NULL, NULL, 3, 'DeptAndChildren',
  NULL, '2026-01-23 14:46:15', NULL, '2026-02-01 19:01:52', 0, 0, 0, 0
WHERE NOT EXISTS (
  SELECT 1 FROM `sys_user` WHERE `username` = 'mask'
);

UPDATE `sys_user`
SET `home_path` = '/larp/home'
WHERE `username` IN ('admin', 'jack', 'mask');

INSERT INTO `sys_user_role` (`id`, `user_id`, `role_id`, `tenant_id`)
SELECT 17, u.`id`, 3, NULL
FROM `sys_user` u
WHERE u.`username` = 'mask'
  AND NOT EXISTS (
    SELECT 1 FROM `sys_user_role` ur WHERE ur.`user_id` = u.`id` AND ur.`role_id` = 3
  );

SET FOREIGN_KEY_CHECKS = 1;
