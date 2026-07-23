package com.mldong.modules.sys.sms;

import com.mldong.modules.sys.dto.SendResult;

import java.util.List;
import java.util.Map;

/**
 * 短信核心服务接口(框架内部,业务方请用 {@code SmsApi})
 *
 * @author mldong
 * @date 2026-07-22
 */
public interface SmsService {

    /**
     * 发送验证码(框架内部流程:限流 → 生成验证码 → 存 Redis → 异步调度)
     *
     * @param phone   手机号
     * @param bizType 业务类型 code
     * @param ip      客户端 IP(可空)
     * @return SendResult 含 taskId
     */
    SendResult sendVerificationCode(String phone, Integer bizType, String ip);

    /**
     * 校验验证码(一次性消费)
     *
     * @param phone   手机号
     * @param bizType 业务类型 code
     * @param code    用户输入的验证码
     * @return true=通过
     */
    boolean verifyCode(String phone, Integer bizType, String code);

    /**
     * 发送通知短信
     */
    SendResult sendNotification(String phone, Integer bizType, Map<String, String> params, String ip);

    /**
     * 批量发送通知
     */
    List<SendResult> batchSendNotification(List<String> phones, Integer bizType, Map<String, String> params, String ip);
}