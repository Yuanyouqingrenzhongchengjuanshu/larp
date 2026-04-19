SET FOREIGN_KEY_CHECKS = 0;

INSERT INTO `sys_user` (
  `username`, `password`, `password_set`, `nickname`, `real_name`, `avatar`, `email`, `phone`,
  `gender`, `status`, `home_path`, `remark`, `introduction`, `tenant_id`, `dept_id`, `data_scope`,
  `create_by`, `update_by`, `deleted`, `points`, `frozen_points`, `reward_points`
)
SELECT
  'chen',
  '$2a$10$ADwBAjEg4peTpiSdft9NxOwQr.jhOeADsAl6pnEtnao20xJ9qUmUW',
  1,
  'Chen',
  'Chen Wen',
  'https://api.dicebear.com/9.x/bottts-neutral/svg?seed=chen',
  'chen@triflow.com',
  '13800000005',
  1,
  1,
  '/larp/home',
  'local three-player larp demo user',
  NULL,
  NULL,
  3,
  'DeptAndChildren',
  NULL,
  NULL,
  0,
  0,
  0,
  0
WHERE NOT EXISTS (
  SELECT 1 FROM `sys_user` WHERE `username` = 'chen'
);

INSERT INTO `sys_user_role` (`user_id`, `role_id`, `tenant_id`)
SELECT u.`id`, 3, NULL
FROM `sys_user` u
WHERE u.`username` = 'chen'
  AND NOT EXISTS (
    SELECT 1 FROM `sys_user_role` ur WHERE ur.`user_id` = u.`id` AND ur.`role_id` = 3
  );

SET FOREIGN_KEY_CHECKS = 1;
