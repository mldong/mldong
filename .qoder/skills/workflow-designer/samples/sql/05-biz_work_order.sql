-- ----------------------------
-- 表结构：工单申请
-- 流程设计器导入文件：05-work-order.json
-- ----------------------------
DROP TABLE IF EXISTS `biz_work_order`;
CREATE TABLE `biz_work_order` (
  `id` bigint(20) NOT NULL COMMENT '主键',
  `title` varchar(255) NULL COMMENT '工单标题',
  `content` varchar(500) NULL COMMENT '工单内容',
  `type` varchar(64) NULL COMMENT '问题类型',
  `priority` varchar(64) NULL COMMENT '优先级',
  `attachment` varchar(255) NULL COMMENT '附件',
  `assignee` bigint(20) NULL COMMENT '指定受理人',
  `solution` varchar(500) NULL COMMENT '解决方案',
  `test_required` tinyint(1) NULL COMMENT '是否需要测试',
  `test_result` varchar(64) NULL COMMENT '测试结果',
  `test_remark` varchar(500) NULL COMMENT '测试备注',
  `escalate_reason` varchar(500) NULL COMMENT '升级原因',
  `satisfaction` int(11) NULL COMMENT '满意度',
  `feedback` varchar(500) NULL COMMENT '用户反馈',
  `process_instance_id` bigint(20) NULL COMMENT '流程实例ID',
  `apply_user_id` bigint(20) NULL COMMENT '发起人用户ID',
  `apply_dept_id` bigint(20) NULL COMMENT '发起人部门ID',
  `create_time` datetime(3) NULL DEFAULT NULL COMMENT '创建时间',
  `create_user` bigint(20) NULL DEFAULT NULL COMMENT '创建用户',
  `update_time` datetime(3) NULL DEFAULT NULL COMMENT '更新时间',
  `update_user` bigint(20) NULL DEFAULT NULL COMMENT '更新用户',
  `is_deleted` tinyint(1) NULL DEFAULT 0 COMMENT '是否删除',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '工单申请' ROW_FORMAT = Dynamic;

-- ----------------------------
-- 字典数据：工单类型、工单优先级
-- 雪花ID格式：189{补0(10位)}{机器ID(2位)}{序列号(4位)}，共19位
-- 189 = 固定前缀
-- 机器ID = 文件序号（05）
-- 序列号 = 顺序递增
-- ----------------------------
INSERT INTO `sys_dict` VALUES (18900000000050001, '工单类型', 'biz_work_order_type', 1, 'default', 1, 1, '工单处理流程使用', NOW(), NULL, NOW(), NULL, 0);
INSERT INTO `sys_dict_item` VALUES (18900000000050002, 18900000000050001, '技术问题', 'TECH', 1, 1, NULL, NOW(), NULL, NOW(), NULL, 0);
INSERT INTO `sys_dict_item` VALUES (18900000000050003, 18900000000050001, '咨询问题', 'CONSULT', 2, 1, NULL, NOW(), NULL, NOW(), NULL, 0);
INSERT INTO `sys_dict_item` VALUES (18900000000050004, 18900000000050001, '投诉问题', 'COMPLAINT', 3, 1, NULL, NOW(), NULL, NOW(), NULL, 0);

INSERT INTO `sys_dict` VALUES (18900000000050011, '工单优先级', 'biz_work_order_priority', 1, 'default', 2, 1, '工单处理流程使用', NOW(), NULL, NOW(), NULL, 0);
INSERT INTO `sys_dict_item` VALUES (18900000000050012, 18900000000050011, '紧急', 'URGENT', 1, 1, NULL, NOW(), NULL, NOW(), NULL, 0);
INSERT INTO `sys_dict_item` VALUES (18900000000050013, 18900000000050011, '高', 'HIGH', 2, 1, NULL, NOW(), NULL, NOW(), NULL, 0);
INSERT INTO `sys_dict_item` VALUES (18900000000050014, 18900000000050011, '中', 'MEDIUM', 3, 1, NULL, NOW(), NULL, NOW(), NULL, 0);
INSERT INTO `sys_dict_item` VALUES (18900000000050015, 18900000000050011, '低', 'LOW', 4, 1, NULL, NOW(), NULL, NOW(), NULL, 0);

INSERT INTO `sys_dict` VALUES (18900000000050021, '测试结果', 'biz_work_order_test_result', 1, 'default', 3, 1, '工单处理流程使用', NOW(), NULL, NOW(), NULL, 0);
INSERT INTO `sys_dict_item` VALUES (18900000000050022, 18900000000050021, '通过', 'PASS', 1, 1, NULL, NOW(), NULL, NOW(), NULL, 0);
INSERT INTO `sys_dict_item` VALUES (18900000000050023, 18900000000050021, '不通过', 'FAIL', 2, 1, NULL, NOW(), NULL, NOW(), NULL, 0);
