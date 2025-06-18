CREATE TABLE `sys_role_dept`  (
  `id` bigint(20) NOT NULL COMMENT '主键',
  `role_id` bigint(20) NOT NULL COMMENT '角色ID',
  `dept_id` bigint(20) NOT NULL COMMENT '部门ID',
  PRIMARY KEY (`id`),
  INDEX `idx_role_dept_rid`(`role_id`) USING BTREE,
  INDEX `idx_role_dept_did`(`dept_id`) USING BTREE
) COMMENT = 'r_角色部门关系';