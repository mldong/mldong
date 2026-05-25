-- ----------------------------
-- 表结构：报销申请
-- 流程设计器导入文件：04-reimbursement.json
-- ----------------------------
DROP TABLE IF EXISTS `biz_reimbursement`;
CREATE TABLE `biz_reimbursement` (
  `id` bigint(20) NOT NULL COMMENT '主键',
  `amount` decimal(10,2) NULL COMMENT '报销金额',
  `type` varchar(64) NULL COMMENT '报销类型',
  `reason` varchar(500) NULL COMMENT '报销原因',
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
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '报销申请' ROW_FORMAT = Dynamic;

-- ----------------------------
-- 字典数据：报销类型
-- 雪花ID格式：189{补0(10位)}{机器ID(2位)}{序列号(4位)}，共19位
-- 189 = 固定前缀
-- 机器ID = 文件序号（04）
-- 序列号 = 顺序递增
-- ----------------------------
INSERT INTO `sys_dict` VALUES (18900000000040001, '报销类型', 'biz_reimbursement_type', 1, 'default', 1, 1, '报销申请表单使用', NOW(), NULL, NOW(), NULL, 0);
INSERT INTO `sys_dict_item` VALUES (18900000000040002, 18900000000040001, '差旅报销', 'TRAVEL', 1, 1, NULL, NOW(), NULL, NOW(), NULL, 0);
INSERT INTO `sys_dict_item` VALUES (18900000000040003, 18900000000040001, '办公用品', 'OFFICE', 2, 1, NULL, NOW(), NULL, NOW(), NULL, 0);
INSERT INTO `sys_dict_item` VALUES (18900000000040004, 18900000000040001, '招待费用', 'ENTERTAIN', 3, 1, NULL, NOW(), NULL, NOW(), NULL, 0);
