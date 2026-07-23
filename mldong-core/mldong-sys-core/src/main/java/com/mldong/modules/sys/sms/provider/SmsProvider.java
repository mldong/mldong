package com.mldong.modules.sys.sms.provider;

import com.mldong.modules.sys.api.SmsApi;
import com.mldong.modules.sys.dto.SendResult;
import com.mldong.modules.sys.sms.SmsService;
import com.mldong.util.HttpServletUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * SmsApi 框架实现(委托给 SmsService)
 * <p>
 * 注册为 {@code @RestController} 让 {@code SpringUtil.getBean(SmsApi.class)} 可用
 * (同模块 Bean 走 @Autowired 注入即可,跨模块走 SpringUtil 取 Bean)
 * </p>
 *
 * @author mldong
 * @date 2026-07-22
 */
@Slf4j
@RestController
@RequiredArgsConstructor
public class SmsProvider implements SmsApi {

    private final SmsService smsService;

    @Override
    public SendResult sendVerificationCode(String phone, Integer bizType) {
        return smsService.sendVerificationCode(phone, bizType, HttpServletUtil.getClientIP());
    }

    @Override
    public boolean verifyCode(String phone, Integer bizType, String code) {
        return smsService.verifyCode(phone, bizType, code);
    }

    @Override
    public SendResult sendNotification(String phone, Integer bizType, Map<String, String> params) {
        return smsService.sendNotification(phone, bizType, params, HttpServletUtil.getClientIP());
    }

    @Override
    public List<SendResult> batchSendNotification(List<String> phones, Integer bizType, Map<String, String> params) {
        return smsService.batchSendNotification(phones, bizType, params, HttpServletUtil.getClientIP());
    }
}