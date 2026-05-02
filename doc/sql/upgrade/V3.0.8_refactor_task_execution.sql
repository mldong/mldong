SET FOREIGN_KEY_CHECKS=0;

CREATE TABLE `sys_task_execution_history`  (
  `id` bigint(20) NOT NULL COMMENT '主键',
  `task_name` varchar(100) NOT NULL COMMENT '任务名称',
  `spring_bean_name` varchar(100) NOT NULL COMMENT 'springbean名称',
  `biz_id` bigint(20) NOT NULL COMMENT '业务ID',
  `task_state` int(11) NULL COMMENT '任务状态(2=成功, 9=失败-终态)',
  `finished_time` datetime(3) NULL COMMENT '最新执行时间',
  `allow_max_error_count` int(11) NULL DEFAULT 1000 COMMENT '允许最大失败次数',
  `error_count` int(11) NULL DEFAULT 0 COMMENT '运行失败次数',
  `error_reason` text NULL COMMENT '最近运行错误原因',
  `variable` text NULL COMMENT '扩展属性JSON',
  `create_time` datetime(3) NULL COMMENT '创建时间',
  `create_user` bigint(20) NULL COMMENT '创建用户',
  `update_time` datetime(3) NULL COMMENT '更新时间',
  `update_user` bigint(20) NULL COMMENT '更新用户',
  PRIMARY KEY (`id`),
  INDEX `idx_task_e_h_biz_id`(`biz_id`) USING BTREE
) COMMENT = '已完成任务的历史归档';

CREATE TABLE `sys_task_execution_queue`  (
  `id` bigint(20) NOT NULL COMMENT '主键',
  `task_name` varchar(100) NOT NULL COMMENT '任务名称',
  `spring_bean_name` varchar(100) NOT NULL COMMENT 'springbean名称',
  `biz_id` bigint(20) NOT NULL COMMENT '业务ID',
  `task_state` int(11) NULL COMMENT '任务状态(0:未开始；1：执行中；9：执行失败-待重试)',
  `latest_execution_time` datetime(3) NULL COMMENT '最新执行时间',
  `allow_max_error_count` int(11) NULL DEFAULT 1000 COMMENT '允许最大失败次数',
  `error_count` int(11) NULL DEFAULT 0 COMMENT '运行失败次数',
  `error_reason` text NULL COMMENT '最近运行错误原因',
  `variable` text NULL COMMENT '扩展属性JSON',
  `create_time` datetime(3) NULL COMMENT '创建时间',
  `create_user` bigint(20) NULL COMMENT '创建用户',
  `update_time` datetime(3) NULL COMMENT '更新时间',
  `update_user` bigint(20) NULL COMMENT '更新用户',
  PRIMARY KEY (`id`),
  INDEX `idx_task_e_q_biz_id`(`biz_id`) USING BTREE
) COMMENT = '待执行任务队列';

DROP TABLE IF EXISTS `sys_task_run_history_data`;

DROP TABLE IF EXISTS `sys_task_running_data`;

SET FOREIGN_KEY_CHECKS=1;