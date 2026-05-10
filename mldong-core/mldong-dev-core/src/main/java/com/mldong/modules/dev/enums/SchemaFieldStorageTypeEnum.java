package com.mldong.modules.dev.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.mldong.annotation.DictEnum;
import com.mldong.base.CodedEnum;

import java.util.Arrays;

/**
 * @author mldong
 * @Description 模型字段存储类型
 * @date 2024-01-19
 */
@DictEnum(key = "dev_schema_field_storage_type", name = "模型字段存储类型")
public enum SchemaFieldStorageTypeEnum implements CodedEnum {
    NORMAL(1, "普通字段"),
    EXPAND(2, "对象展开到主表"),
    JSON(3, "JSON字符串存储"),
    ONE2ONE(4, "一对一关联表"),
    ONE2MANY(5, "一对多子表");

    private Integer code;
    private String message;

    @JsonCreator
    public static SchemaFieldStorageTypeEnum forValue(Integer value) {
        return CodedEnum.codeOf(SchemaFieldStorageTypeEnum.class, value).get();
    }

    @JsonCreator
    public static SchemaFieldStorageTypeEnum forValue(String message) {
        return Arrays.stream(SchemaFieldStorageTypeEnum.values()).filter(v -> v.getMessage().equals(message)).findFirst().get();
    }

    SchemaFieldStorageTypeEnum(Integer code, String message) {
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

    @Override
    public Class<?> getDataType() {
        return Integer.class;
    }
}
