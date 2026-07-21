-- e2e 测试数据准备(sys_message 多端已读独立改造)
-- 用法:在 mldong_test 库跑本脚本构造测试数据
-- 注意:不依赖 sys_user 表(因 mldong_test 库未初始化基线表),receiver_user_id 用常量

-- 清理(幂等)
DELETE FROM sys_message WHERE id BETWEEN 9000000000000000001 AND 9000000000000009999;

-- 测试用户约定(虚构 user_id,与 sys_user 解耦):
--   bs_user  = 9000000000000000001  BS 端用户
--   app_user = 9000000000000000002  APP 端用户
--   app_user2 = 9000000000000000003 另一个 APP 端用户

-- 5 条测试消息
INSERT INTO sys_message
  (id, title, content, msg_type, biz_type, biz_id, receiver_user_id, sender_user_id, sender_name, url, variable, is_read, is_deleted, create_time)
VALUES
  -- msg1: BS 端工作流-审批
  (9000000000000000001, '审批待办', 'BS 端工作流-审批内容', 10, 'PLATFORM_11', 100, 9000000000000000001, 0, '系统', NULL, '{}', 0, 0, NOW(3)),
  -- msg2: BS 端订单通知
  (9000000000000000002, '订单通知', 'BS 端订单通知内容', 20, 'PLATFORM_21', 200, 9000000000000000001, 0, '系统', NULL, '{}', 0, 0, NOW(3)),
  -- msg3: APP 端工作流-审批
  (9000000000000000003, '审批待办', 'APP 端工作流-审批内容', 10, 'APP_11', 100, 9000000000000000002, 0, '系统', NULL, '{}', 0, 0, NOW(3)),
  -- msg4: APP 端订单通知
  (9000000000000000004, '订单通知', 'APP 端订单通知内容', 20, 'APP_21', 200, 9000000000000000002, 0, '系统', NULL, '{}', 0, 0, NOW(3)),
  -- msg5: 存量数据(无前缀,模拟历史 BS 端调用)
  (9000000000000000005, '存量消息', '无前缀的存量消息', 10, 'WORKFLOW', 999, 9000000000000000001, 0, '系统', NULL, '{}', 0, 0, NOW(3));