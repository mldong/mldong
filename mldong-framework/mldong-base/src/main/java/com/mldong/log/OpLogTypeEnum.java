package com.mldong.log;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.mldong.annotation.DictEnum;
import com.mldong.base.CodedEnum;

/**
 * @author mldong
 * @date 2025/12/17
 */
@DictEnum(key = "sys_op_log_op_type", name = "系统日志操作类型")
public enum OpLogTypeEnum implements CodedEnum {
    LOGIN(0, "登录"),
    QUERY(1, "查询"),
    ADD(2, "新增"),
    UPDATE(3, "修改"),
    DELETE(4, "删除"),
    LOGOUT(5, "主动注销"),
    UPLOAD(8, "上传"),
    DOWNLOAD(9, "下载"),
    OTHER(10, "其他"),
    EXPORT(12, "导出");

    private Integer code;
    private String message;

    @JsonCreator
    public static OpLogTypeEnum forValue(Object value) {
        return CodedEnum.codeOf(OpLogTypeEnum.class, value).get();
    }

    OpLogTypeEnum(Integer code, String message) {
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
