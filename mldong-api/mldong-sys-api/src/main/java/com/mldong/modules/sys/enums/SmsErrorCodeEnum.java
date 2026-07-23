package com.mldong.modules.sys.enums;

import com.mldong.base.ErrEnum;

/**
 * 短信模块错误码
 *
 * @author mldong
 * @date 2026-07-22
 */
public enum SmsErrorCodeEnum implements ErrEnum {
    /** 手机号格式错误 */
    PHONE_INVALID(99990801, "手机号格式错误"),
    /** 业务类型不支持(bizType 错误) */
    BIZ_TYPE_INVALID(99990802, "业务类型不支持"),
    /** 限流超出 */
    RATE_LIMIT_EXCEEDED(99990803, "请求过于频繁,请稍后再试"),
    /** 模板不存在 */
    TEMPLATE_NOT_FOUND(99990804, "短信模板不存在"),
    /** 发送失败(厂商异常) */
    SEND_FAILED(99990805, "短信发送失败"),
    /** 验证码错误或已过期 */
    CODE_INVALID(99990806, "验证码错误或已过期"),
    /** 验证码已使用过(一次性) */
    CODE_CONSUMED(99990807, "验证码已使用"),
    ;

    private final Integer code;
    private final String message;

    SmsErrorCodeEnum(Integer code, String message) {
        this.code = code;
        this.message = message;
    }

    @Override
    public Integer getCode() {
        return code;
    }

    @Override
    public String getMessage() {
        return message;
    }
}