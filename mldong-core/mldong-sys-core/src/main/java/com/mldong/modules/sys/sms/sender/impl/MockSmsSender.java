package com.mldong.modules.sys.sms.sender.impl;

import cn.hutool.core.util.StrUtil;
import com.mldong.modules.sys.api.SmsSender;
import com.mldong.modules.sys.dto.SmsSendResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Mock 短信发送器(本期完整实现)
 * <p>
 * dev/test 环境使用:仅打日志,不真实发送。验证码硬编码 8888(由 SmsService 生成 6 位,
 * 这里通过 content 输出,业务方可断言日志里包含 code)。
 * </p>
 *
 * @author mldong
 * @date 2026-07-22
 */
@Slf4j
@Component
public class MockSmsSender implements SmsSender {

    @Override
    public String getProviderName() {
        return "mock";
    }

    @Override
    public String getProviderLabel() {
        return "Mock 模拟";
    }

    @Override
    public SmsSendResult send(String phone, String content, Map<String, String> params) {
        log.info("[MockSms] phone={} content={} params={}", phone, content, params);
        // 模拟"成功",返回时间戳作为 messageId
        String messageId = "mock-" + System.currentTimeMillis();
        // 防御性校验:content 不应为空
        if (StrUtil.isBlank(content)) {
            return SmsSendResult.failure("短信内容为空");
        }
        return SmsSendResult.success(messageId);
    }
}