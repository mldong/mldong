package com.mldong.util;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.dromara.hutool.core.map.Dict;
import org.dromara.hutool.json.JSONObject;

import java.io.IOException;
import java.util.List;
import java.util.Map;

public class JsonTool {
    private static final ObjectMapper objectMapper = new ObjectMapper();

    static {
        // 注册 JavaTimeModule 以支持 Java 8 日期时间类型
        objectMapper.registerModule(new JavaTimeModule());
        // 禁用日期时间序列化为时间戳
        // objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        objectMapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);        // 创建 SimpleModule 并添加自定义序列化器
        SimpleModule module = new SimpleModule();
        // Long 类型序列化为字符串
        module.addSerializer(Long.class, ToStringSerializer.instance);
        module.addSerializer(Long.TYPE, ToStringSerializer.instance);
        // JSONObject 类型序列化为 Map
        module.addSerializer(JSONObject.class, new JsonSerializer<JSONObject>() {
            @Override
            public void serialize(JSONObject entries, JsonGenerator jsonGenerator, SerializerProvider serializerProvider) throws IOException {
                jsonGenerator.writeObject(entries.toBean(Map.class));
            }
        });

        // 注册模块
        objectMapper.registerModule(module);
    }

    /**
     * 将对象转换为 JSON 字符串
     *
     * @param obj 对象
     * @return JSON 字符串
     */
    public static String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("对象转 JSON 字符串失败", e);
        }
    }

    /**
     * 将 JSON 字符串转换为对象
     *
     * @param json  JSON 字符串
     * @param clazz 目标对象类型
     * @param <T>   目标对象类型
     * @return 对象
     */
    public static <T> T fromJson(String json, Class<T> clazz) {
        if (json == null || json.isEmpty()) {
            // 种子/历史数据的 variable、attr 列可为 NULL；boot2 用 hutool toBean 容忍 null，Jackson 会直接抛
            if (clazz == Dict.class) {
                return clazz.cast(new Dict());
            }
            if (clazz == cn.hutool.core.lang.Dict.class) {
                return clazz.cast(new cn.hutool.core.lang.Dict());
            }
            return null;
        }
        try {
            return objectMapper.readValue(json, clazz);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("JSON 字符串转对象失败", e);
        }
    }
    /**
     * 将 JSON 字符串转换为对象
     *
     * @param json  JSON bytes
     * @param clazz 目标对象类型
     * @param <T>   目标对象类型
     * @return 对象
     */
    public static <T> T fromJson(byte[] json, Class<T> clazz) {
        try {
            return objectMapper.readValue(json, clazz);
        } catch (IOException e) {
            throw new RuntimeException("JSON 字符串转对象失败", e);
        }
    }
    /**
     * 将 JSON 字符串转换为对象
     *
     * @param json  JSON 字符串
     * @return 对象
     */
    public static Dict fromJson(String json) {
        if (json == null || json.isEmpty()) {
            return new Dict();
        }
        try {
            return objectMapper.readValue(json, Dict.class);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("JSON 字符串转对象失败", e);
        }
    }
    /**
     * 将 JSON 字符串转换为对象
     *
     * @param bytes  JSON 字符串
     * @return 对象
     */
    public static Dict fromJson(byte[] bytes) {
        try {
            return objectMapper.readValue(bytes, Dict.class);
        } catch (Exception e) {
            throw new RuntimeException("JSON 字符串转对象失败", e);
        }
    }
    /**
     * 将 JSON 字符串转换为 List 对象
     *
     * @param json  JSON 字符串
     * @param clazz List 中元素的类型
     * @param <T>   List 中元素的泛型类型
     * @return List<T> 对象
     */
    public static <T> List<T> fromJsonToList(String json, Class<T> clazz) {
        try {
            return objectMapper.readValue(json, objectMapper.getTypeFactory().constructCollectionType(List.class, clazz));
        } catch (JsonProcessingException e) {
            throw new RuntimeException("JSON 字符串转 List 失败", e);
        }
    }

    /**
     * 将对象转换为格式化的 JSON 字符串（美化输出）
     *
     * @param obj 对象
     * @return 格式化的 JSON 字符串
     */
    public static String toPrettyJson(Object obj) {
        try {
            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("对象转格式化 JSON 字符串失败", e);
        }
    }
}
