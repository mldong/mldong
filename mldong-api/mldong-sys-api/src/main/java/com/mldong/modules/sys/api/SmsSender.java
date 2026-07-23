package com.mldong.modules.sys.api;

import com.mldong.modules.sys.dto.SmsSendResult;

import java.util.Map;

/**
 * 短信发送器接口(Strategy 模式)
 * <p>
 * 框架能力:多个 sender 同时注册为 {@code @Component},运行时由
 * {@code SmsSenderHolder} 按 sys_config {@code SMS_SENDER} 配置选 sender。
 * 业务方补 {@code AliyunSmsSender.send()} 真实实现即可激活阿里云厂商。
 * </p>
 *
 * <h3>v0.7 接口签名说明:</h3>
 * <ul>
 *   <li>模板渲染由 {@code SmsTaskExecutor} 完成</li>
 *   <li>sender 拿渲染好的 content 直接发给厂商</li>
 *   <li>sender 不需要知道 bizType,职责更单一</li>
 * </ul>
 *
 * @author mldong
 * @date 2026-07-22
 */
public interface SmsSender {

    /**
     * 厂商标识(用于 sys_config.SMS_SENDER 匹配 + 日志)
     */
    String getProviderName();

    /**
     * 厂商展示名称(用于前端下拉列表 label)
     */
    String getProviderLabel();

    /**
     * 发送短信
     *
     * @param phone   手机号
     * @param content 渲染好的短信内容(已替换 ${code} 等占位符)
     * @param params  模板参数(部分厂商可能还需要,如阿里云 template_code)
     * @return SmsSendResult.isSuccess + messageId
     */
    SmsSendResult send(String phone, String content, Map<String, String> params);
}