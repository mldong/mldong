
ALTER TABLE `sys_role` ADD COLUMN `sort` bigint(20) NULL DEFAULT 999 COMMENT '排序' AFTER `code`;

ALTER TABLE `sys_role` ADD COLUMN `data_scope` int(11) NULL COMMENT '数据范围(1: 全部数据权限; 2: 自定义数据权限; 3: 本部门数据权限; 4: 本部门及以下部门权限; 5: 仅本人数据权限)' AFTER `enabled`;
