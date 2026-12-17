package com.mldong.sso;

import com.mldong.base.ErrEnum;

/**
 * 单点登录相关错误码
 */
public enum SsoErrEnum implements ErrEnum {
    SSO_DISABLED(10041012, "单点登录未启用"),
    SSO_CONFIG_INVALID(10041013, "单点登录配置无效"),
    SSO_TARGET_INVALID(10041014, "目标系统配置无效或不存在"),
    SSO_TICKET_INVALID(10041015, "单点登录票据无效"),
    SSO_TICKET_EXPIRED(10041016, "单点登录票据已过期"),
    SSO_TICKET_REPLAYED(10041017, "单点登录票据已使用"),
    SSO_USER_NOT_FOUND(10041018, "单点登录用户不存在"),
    SSO_USER_CREATE_FAIL(10041019, "单点登录自动创建用户失败"),
    SSO_USER_LOCKED(10041020, "单点登录用户已被锁定"),
    SSO_REDIRECT_INVALID(10041021, "单点登录跳转地址无效"),
    SSO_KEY_NOT_CONFIGURED(10041022, "单点登录验签密钥未配置"),
    ;

    private final Integer code;
    private final String message;

    SsoErrEnum(Integer code, String message) {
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
