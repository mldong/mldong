CREATE TABLE `sys_sms_template` (
  `id` bigint(20) NOT NULL COMMENT '主键',
  `biz_type` int(11) NOT NULL COMMENT '业务类型(对应业务方 XxxSmsBizTypeEnum.code)',
  `template_code` varchar(64) NOT NULL COMMENT '模板编码(= SmsBizTypeEnum.name())',
  `provider` varchar(32) NOT NULL COMMENT '厂商:mock/aliyun/tencent',
  `content` text NOT NULL COMMENT '模板内容(含 ${code} 等占位符)',
  `signature` varchar(64) DEFAULT NULL COMMENT '短信签名',
  `enabled` tinyint(1) DEFAULT 1 COMMENT '是否启用',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `create_user` bigint(20) DEFAULT NULL,
  `create_time` datetime(3) DEFAULT NULL,
  `update_user` bigint(20) DEFAULT NULL,
  `update_time` datetime(3) DEFAULT NULL,
  `is_deleted` tinyint(1) DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_biz_type_provider` (`biz_type`, `provider`, `is_deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='短信模板';

-- 初始化 mock 厂商的默认模板(业务方按需扩展)
-- 注意:这里只插 mock provider 的占位模板,真实模板由业务方在 feature 分支插入