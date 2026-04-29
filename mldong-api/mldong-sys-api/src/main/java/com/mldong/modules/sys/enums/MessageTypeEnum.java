package com.mldong.modules.sys.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.mldong.annotation.DictEnum;
import com.mldong.base.CodedEnum;

@DictEnum(key = "sys_message_msg_type", name = "站内消息类型")
public enum MessageTypeEnum implements CodedEnum {
    TODO(10, "待办消息"),
    NOTICE(20, "通知消息"),
    WARN (30, "预警消息");
    ;
    private Integer code;
    private String message;

    @JsonCreator
    public static MessageTypeEnum forValue(Object value) {
        return CodedEnum.codeOf(MessageTypeEnum.class, value).get();
    }

    MessageTypeEnum(Integer code, String message) {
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
