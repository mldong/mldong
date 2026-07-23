package com.mldong.modules.sys.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaIgnore;
import com.mldong.base.CommonResult;
import com.mldong.modules.sys.api.SmsApi;
import com.mldong.modules.sys.dto.SendResult;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Map;

/**
 * 短信 HTTP 端点(框架提供,业务方无需写 controller)
 *
 * @author mldong
 * @date 2026-07-22
 */
@RestController
@Tag(name = "短信管理")
@RequiredArgsConstructor
public class SmsController {

    private final SmsApi smsApi;

    /**
     * 发送验证码(公开,不需登录,靠 SmsRateLimiter 限流)
     */
    @PostMapping("/sys/sms/sendCode")
    @Operation(summary = "发送短信验证码")
    @SaIgnore
    public CommonResult<SendResult> sendCode(@RequestBody @Valid SendCodeParam param) {
        return CommonResult.data(smsApi.sendVerificationCode(param.getPhone(), param.getBizType()));
    }

    /**
     * 校验验证码(服务间调用,不暴露给前端)
     */
    @PostMapping("/sys/sms/verifyCode")
    @Operation(summary = "校验短信验证码")
    @SaIgnore
    public CommonResult<Boolean> verifyCode(@RequestBody @Valid VerifyCodeParam param) {
        return CommonResult.data(smsApi.verifyCode(param.getPhone(), param.getBizType(), param.getCode()));
    }

    /**
     * 发送通知(管理员操作,需登录 + 权限码)
     */
    @PostMapping("/sys/sms/sendNotification")
    @Operation(summary = "发送通知短信")
    @SaCheckPermission("sys:sms:sendNotification")
    public CommonResult<SendResult> sendNotification(@RequestBody @Valid SendNotificationParam param) {
        return CommonResult.data(smsApi.sendNotification(param.getPhone(), param.getBizType(), param.getParams()));
    }

    /**
     * 批量发送通知(管理员操作)
     */
    @PostMapping("/sys/sms/batchSendNotification")
    @Operation(summary = "批量发送通知短信")
    @SaCheckPermission("sys:sms:batchSendNotification")
    public CommonResult<List<SendResult>> batchSendNotification(@RequestBody @Valid BatchSendNotificationParam param) {
        return CommonResult.data(smsApi.batchSendNotification(param.getPhones(), param.getBizType(), param.getParams()));
    }

    // ============== 入参 DTO ==============

    @Data
    @Validated
    public static class SendCodeParam {
        @NotBlank
        private String phone;
        @NotNull
        private Integer bizType;
    }

    @Data
    @Validated
    public static class VerifyCodeParam {
        @NotBlank
        private String phone;
        @NotNull
        private Integer bizType;
        @NotBlank
        private String code;
    }

    @Data
    @Validated
    public static class SendNotificationParam {
        @NotBlank
        private String phone;
        @NotNull
        private Integer bizType;
        @NotEmpty
        private Map<String, String> params;
    }

    @Data
    @Validated
    public static class BatchSendNotificationParam {
        @NotEmpty
        private List<String> phones;
        @NotNull
        private Integer bizType;
        @NotEmpty
        private Map<String, String> params;
    }
}