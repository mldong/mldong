-- 短信模块系统配置初始化
-- 配合 ConstantsInitListener 启动加载,所有 SmsProperties 通过 ConstantContextHolder 读取
-- 列顺序: id, name, code, group_code, content, is_sys, enabled, remark, create_time, create_user, update_time, update_user, is_deleted

INSERT INTO `sys_config` (`id`, `name`, `code`, `group_code`, `content`, `is_sys`, `enabled`, `remark`, `create_time`, `create_user`, `update_time`, `update_user`, `is_deleted`) VALUES
(9000000000000000101, '短信厂商',           'SMS_SENDER',                  'sms',  'mock', 0, 1, '本期只 mock;aliyun/tencent 业务方补 send() 后切换', NOW(3), 1, NOW(3), 1, 0),
(9000000000000000102, '验证码位数',         'SMS_CODE_LENGTH',             'sms',  '6',    0, 1, NULL, NOW(3), 1, NOW(3), 1, 0),
(9000000000000000103, '验证码TTL(秒)',     'SMS_CODE_TTL_SECONDS',        'sms',  '300',  0, 1, NULL, NOW(3), 1, NOW(3), 1, 0),
(9000000000000000104, '模板缓存TTL(秒)',   'SMS_TEMPLATE_CACHE_SECONDS',  'sms',  '600',  0, 1, NULL, NOW(3), 1, NOW(3), 1, 0),
(9000000000000000105, '限流-同号1分钟',    'SMS_RATELIMIT_PHONE_1MIN',    'sms',  '1',    0, 1, NULL, NOW(3), 1, NOW(3), 1, 0),
(9000000000000000106, '限流-同号1小时',    'SMS_RATELIMIT_PHONE_1HOUR',   'sms',  '5',    0, 1, NULL, NOW(3), 1, NOW(3), 1, 0),
(9000000000000000107, '限流-同号1天',      'SMS_RATELIMIT_PHONE_1DAY',    'sms',  '10',   0, 1, NULL, NOW(3), 1, NOW(3), 1, 0),
(9000000000000000108, '限流-同IP1分钟',    'SMS_RATELIMIT_IP_1MIN',       'sms',  '10',   0, 1, NULL, NOW(3), 1, NOW(3), 1, 0);