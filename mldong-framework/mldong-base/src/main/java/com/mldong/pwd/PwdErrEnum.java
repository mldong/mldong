package com.mldong.pwd;

import com.mldong.base.ErrEnum;

/**
 * 口令安全相关错误码（10041023~10041029）
 */
public enum PwdErrEnum implements ErrEnum {
    PWD_MUST_CHANGE(10041023, "密码为初始默认密码，请先修改密码"),
    PWD_EXPIRED(10041024, "密码已超过有效期，请修改密码"),
    PWD_WEAK(10041025, "密码不满足强度要求"),
    PWD_IN_HISTORY(10041026, "新密码与近期使用过的密码相同"),
    ACCOUNT_TEMP_LOCKED(10041027, "登录失败次数过多，账号已临时锁定"),
    LOGIN_PWD_DISABLED(10041028, "当前环境未启用密码登录，请使用其他登录方式"),
    PWD_CONFIG_INVALID(10041029, "口令安全配置无效"),
    ;

    private final Integer code;
    private final String message;

    PwdErrEnum(Integer code, String message) {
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
