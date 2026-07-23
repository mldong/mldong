package com.mldong.modules.sys.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.mldong.annotation.DictEnum;
import com.mldong.base.CodedEnum;

/**
 * 短信发送日志状态
 *
 * @author mldong
 * @date 2026-07-22
 */
@DictEnum(key = "sys_sms_log_status", name = "短信发送日志状态")
public enum SmsLogStatusEnum implements CodedEnum {
    PENDING(0, "待发送"),
    SUCCESS(1, "成功"),
    FAILED(2, "失败"),
    ;

    private Integer code;
    private String message;

    @JsonCreator
    public static SmsLogStatusEnum forValue(Object value) {
        return CodedEnum.codeOf(SmsLogStatusEnum.class, value).get();
    }

    SmsLogStatusEnum(Integer code, String message) {
        this.code = code;
        this.message = message;
    }

    @JsonValue
    @Override
    public Integer getCode() {
        return this.code;
    }

    @Override
    public String getMessage() {
        return this.message;
    }
}