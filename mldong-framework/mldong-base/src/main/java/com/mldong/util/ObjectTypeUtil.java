package com.mldong.util;

import com.mldong.exception.ServiceException;

import java.util.regex.Pattern;

/**
 * 文件所属对象类型（objectType）校验工具
 * <p>
 * 契约：base/06-文件杂项 UC-0601「objectType 校验面」（UC-0604 分片初始化同规矩）。
 * objectType 是上传接口里调用方直给的字段，属于输入校验面而非元数据面，所以在控制器边界上过闸。
 * 本支当前它只入 sys_file_info.object_type 列、不参与拼路径（path 取 uploadBasePath/yyyyMM），
 * 但 python/nestjs 两支同名字段直接拼进落盘目录并已实测出越界写，契约按最严面统一；
 * 且下一轮分层（hub 案卷 §8④）要让 objectType 进路径，届时这道闸就是唯一防线。
 *
 * @author mldong
 * @since 2026-12-05
 */
public class ObjectTypeUtil {

    private ObjectTypeUtil() {}

    /**
     * 缺省值：缺失/空串/全空白一律回落到它
     */
    public static final String DEFAULT_OBJECT_TYPE = "default";

    /**
     * 合法形状：小写字母、数字、下划线、短横线，长度 1-32
     */
    private static final Pattern OBJECT_TYPE_PATTERN = Pattern.compile("^[a-z0-9_-]{1,32}$");

    /**
     * 校验并归一 objectType（写侧越界闸）
     * <p>
     * 缺失/空串/全空白 → 回落 {@link #DEFAULT_OBJECT_TYPE} 正常放行；
     * 匹配 {@code ^[a-z0-9_-]{1,32}$} → 原样放行；
     * 其余（含 {@code ..}、{@code /}、{@code \}、绝对路径、大写、超 32 字符、控制字符）→
     * 业务失败 99999999（HTTP 仍 200，由 GlobalExceptionHandler 统一出信封）。
     * 拒绝而非静默清洗：清洗会让调用方传错永远看不出来。
     *
     * @param objectType 调用方提交的 objectType，可为 null
     * @return 归一后的合法 objectType，调用方应把返回值同时用于落盘目录与入库字段
     */
    public static String normalize(String objectType) {
        String value = objectType == null ? "" : objectType.trim();
        if (value.isEmpty()) {
            return DEFAULT_OBJECT_TYPE;
        }
        if (!OBJECT_TYPE_PATTERN.matcher(value).matches()) {
            ServiceException.throwBiz(99999999,
                    "objectType 非法，只允许小写字母、数字、下划线和短横线，长度 1-32，请检查 objectType 参数");
        }
        return value;
    }
}
