package com.mldong.modules.sys.sms.sender.impl;

import com.mldong.exception.ServiceException;
import com.mldong.modules.sys.api.SmsSender;
import com.mldong.modules.sys.dto.SmsSendResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 阿里云短信发送器(本期占位 stub)
 * <p>
 * 待业务方申请阿里云账号后,补 send() 真实实现:
 * <ol>
 *   <li>引入阿里云 SDK: {@code com.aliyun:dysmsapi20170525}</li>
 *   <li>从 sys_config 读 AK/SK/SignName/TemplateCode</li>
 *   <li>调 SDK 发送,解析 response.getCode() == "OK" 判断成功</li>
 * </ol>
 *
 * @author mldong
 * @date 2026-07-22
 */
@Slf4j
@Component
public class AliyunSmsSender implements SmsSender {

    @Override
    public String getProviderName() {
        return "aliyun";
    }

    @Override
    public String getProviderLabel() {
        return "阿里云短信";
    }

    @Override
    public SmsSendResult send(String phone, String content, Map<String, String> params) {
        log.warn("[AliyunSms] 占位实现,尚未接入阿里云 SDK。phone={} content={} params={}", phone, content, params);
        throw new ServiceException(99990805, "AliyunSmsSender.send() 尚未实现,请联系框架维护者补 SDK 集成");
    }
}