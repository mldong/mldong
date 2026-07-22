CREATE TABLE `sys_sms_log` (
  `id` bigint(20) NOT NULL COMMENT '主键',
  `task_id` bigint(20) DEFAULT NULL COMMENT 'TaskExecution 任务 ID',
  `phone` varchar(20) NOT NULL COMMENT '手机号',
  `biz_type` int(11) NOT NULL COMMENT '业务类型(与 sys_sms_template.biz_type 一致)',
  `provider` varchar(32) DEFAULT NULL COMMENT '厂商:mock/aliyun/tencent',
  `content` text COMMENT '实际发送内容(渲染后)',
  `status` tinyint(1) NOT NULL DEFAULT 0 COMMENT '0:PENDING / 1:SUCCESS / 2:FAILED',
  `error_msg` varchar(500) DEFAULT NULL COMMENT '失败原因',
  `cost_ms` int(11) DEFAULT NULL COMMENT '耗时(毫秒)',
  `client_ip` varchar(64) DEFAULT NULL COMMENT '客户端 IP',
  `create_time` datetime(3) DEFAULT NULL COMMENT '创建时间',
  `update_time` datetime(3) DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_phone_biz` (`phone`, `biz_type`),
  KEY `idx_status_time` (`status`, `create_time`),
  KEY `idx_biz_type` (`biz_type`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='短信发送日志';