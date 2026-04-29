
CREATE TABLE `sys_message` (
                               `id` bigint(20) NOT NULL COMMENT '主键',
                               `title` varchar(255) NOT NULL COMMENT '标题',
                               `content` text COMMENT '消息内容',
                               `msg_type` int(11) NOT NULL COMMENT '消息类型',
                               `biz_type` varchar(64) NOT NULL COMMENT '业务类型',
                               `biz_id` bigint(20) DEFAULT NULL COMMENT '业务ID',
                               `receiver_user_id` bigint(20) NOT NULL COMMENT '接收人ID',
                               `sender_user_id` bigint(20) NOT NULL COMMENT '发送用户ID',
                               `sender_name` varchar(64) DEFAULT NULL COMMENT '发送人显示名',
                               `url` varchar(255) DEFAULT NULL COMMENT '跳转链接',
                               `variable` text COMMENT '扩展字段JSON',
                               `is_read` int(11) DEFAULT NULL COMMENT '是否已读',
                               `create_user` bigint(20) DEFAULT NULL COMMENT '创建用户',
                               `create_time` datetime(3) DEFAULT NULL COMMENT '创建时间',
                               `update_user` bigint(20) DEFAULT NULL COMMENT '更新用户',
                               `update_time` datetime(3) DEFAULT NULL COMMENT '更新时间',
                               `is_deleted` int(11) DEFAULT NULL COMMENT '是否删除',
                               PRIMARY KEY (`id`),
                               KEY `idx_message_ruid` (`receiver_user_id`) USING BTREE,
                               KEY `idx_message_suid` (`sender_user_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='站内信';