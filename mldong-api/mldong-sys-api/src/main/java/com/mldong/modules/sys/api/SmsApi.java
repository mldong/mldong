package com.mldong.modules.sys.api;

import com.mldong.modules.sys.dto.SendResult;

import java.util.List;
import java.util.Map;

/**
 * 通用短信发送 API（跨模块 Java 接口）
 * <p>
 * 业务方（如 mldong-wat）通过 Spring 注入 {@code SmsApi} 即可调用，
 * 无需关心底层厂商、限流、异步重试等细节。
 * </p>
 *
 * <h3>核心流程：</h3>
 * <pre>
 * 业务方                  SmsApi
 *   │
 *   │ ① sendVerificationCode(phone, bizType)
 *   │   ↓ (限流 + 生成 6 位 + 存 Redis + 异步任务)
 *   │ ← SendResult(taskId)
 *   │
 *   │ ② verifyCode(phone, bizType, code)
 *   │   ↓ (Redis 查 + 一次性消费)
 *   │ ← true / false
 * </pre>
 *
 * @author mldong
 * @date 2026-07-22
 */
public interface SmsApi {

    /**
     * 发送验证码
     * <p>
     * 框架自动完成：手机号格式校验 → 限流 → 生成 6 位数字 → 存 Redis(TTL 5min) →
     * 异步调度 SmsTaskExecutor → 调 sender.send()
     * </p>
     *
     * @param phone   手机号(框架校验格式)
     * @param bizType 业务类型 code(对应业务方 XxxSmsBizTypeEnum.code)
     * @return SendResult 含 taskId(可查 sys_sms_log)
     */
    SendResult sendVerificationCode(String phone, Integer bizType);

    /**
     * 校验验证码(一次性消费,校验通过即删除)
     *
     * @param phone   手机号
     * @param bizType 业务类型 code
     * @param code    用户输入的验证码
     * @return true=通过 / false=失败
     */
    boolean verifyCode(String phone, Integer bizType, String code);

    /**
     * 直接发送通知短信(无验证码,业务方传模板参数)
     * <p>
     * 模板查找规则：后端按 {@code bizType + sys_config.SMS_SENDER} 查 sys_sms_template，
     * 业务方不传 templateCode。
     * </p>
     *
     * @param phone   手机号
     * @param bizType 业务类型 code
     * @param params  模板参数(渲染 ${orderNo} / ${estimatedTime} 等占位符)
     * @return SendResult 含 taskId
     */
    SendResult sendNotification(String phone, Integer bizType, Map<String, String> params);

    /**
     * 批量发送通知(异步)
     *
     * @param phones  手机号列表
     * @param bizType 业务类型 code
     * @param params  模板参数
     * @return 多个 SendResult(与 phones 一一对应)
     */
    List<SendResult> batchSendNotification(List<String> phones, Integer bizType, Map<String, String> params);
}