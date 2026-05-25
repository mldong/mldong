-- ----------------------------
-- 表结构：并行申请
-- 流程设计器导入文件：06-parallel-approval.json
-- ----------------------------
DROP TABLE IF EXISTS `biz_parallel_apply`;
CREATE TABLE `biz_parallel_apply` (
  `id` bigint(20) NOT NULL COMMENT '主键',
  `title` varchar(255) NULL COMMENT '申请标题',
  `amount` decimal(10,2) NULL COMMENT '申请金额',
  `reason` varchar(500) NULL COMMENT '申请原因',
  `attachment` varchar(255) NULL COMMENT '附件',
  `process_instance_id` bigint(20) NULL COMMENT '流程实例ID',
  `apply_user_id` bigint(20) NULL COMMENT '发起人用户ID',
  `apply_dept_id` bigint(20) NULL COMMENT '发起人部门ID',
  `create_time` datetime(3) NULL DEFAULT NULL COMMENT '创建时间',
  `create_user` bigint(20) NULL DEFAULT NULL COMMENT '创建用户',
  `update_time` datetime(3) NULL DEFAULT NULL COMMENT '更新时间',
  `update_user` bigint(20) NULL DEFAULT NULL COMMENT '更新用户',
  `is_deleted` tinyint(1) NULL DEFAULT 0 COMMENT '是否删除',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '并行申请' ROW_FORMAT = Dynamic;
