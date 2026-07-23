package com.mldong.modules.sys.sms.sender.impl;

import com.mldong.exception.ServiceException;
import com.mldong.modules.sys.api.SmsSender;
import com.mldong.modules.sys.dto.SmsSendResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 腾讯云短信发送器(本期占位 stub)
 * <p>
 * 待业务方申请腾讯云账号后,补 send() 真实实现:
 * <ol>
 *   <li>引入腾讯云 SDK: {@code com.tencentcloudapi:tencent-cloud-sdk}</li>
 *   <li>从 sys_config 读 SecretId/SecretKey/AppId</li>
 *   <li>调 SDK 发送,解析 SendStatus 字段判断成功</li>
 * </ol>
 *
 * @author mldong
 * @date 2026-07-22
 */
@Slf4j
@Component
public class TencentSmsSender implements SmsSender {

    @Override
    public String getProviderName() {
        return "tencent";
    }

    @Override
    public String getProviderLabel() {
        return "腾讯云短信";
    }

    @Override
    public SmsSendResult send(String phone, String content, Map<String, String> params) {
        log.warn("[TencentSms] 占位实现,尚未接入腾讯云 SDK。phone={} content={} params={}", phone, content, params);
        throw new ServiceException(99990805, "TencentSmsSender.send() 尚未实现,请联系框架维护者补 SDK 集成");
    }
}