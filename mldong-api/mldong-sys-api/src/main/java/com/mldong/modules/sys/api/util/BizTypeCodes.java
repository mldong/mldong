package com.mldong.modules.sys.api.util;

import cn.hutool.core.util.StrUtil;
import com.mldong.base.CodedEnum;

/**
 * sys_message bizType 字符串工具
 *
 * <p>bizType 字符串格式：<code>{appCode}_{子分类code}</code></p>
 * <ul>
 *   <li>appCode 部分 = <code>MenuAppCodeEnum.name()</code> 字符串（如 "PLATFORM" / "APP"）</li>
 *   <li>子分类 code 部分 = 业务方在自建枚举里定义的 Integer code</li>
 * </ul>
 *
 * <p>示例：</p>
 * <pre>
 * BizTypeCodes.of("PLATFORM", BsBizTypeEnum.WORKFLOW_APPROVE);  // → "PLATFORM_11"
 * BizTypeCodes.extractAppCode("PLATFORM_11");                    // → "PLATFORM"
 * BizTypeCodes.validate("PLATFORM_11");                          // → 不抛异常
 * BizTypeCodes.validate("workflow");                              // → 抛 IllegalArgumentException
 * </pre>
 *
 * <p><b>设计原则</b>：本工具类纯字符串拼接 + 正则校验，<b>不依赖</b>
 * <code>MenuAppCodeEnum</code>（避免跨层依赖：api → core 倒置）。</p>
 * <p>appCode 是否合法由调用方保证（如 <code>LoginUserHolder.getAppCode()</code>）。</p>
 *
 * @author mldong
 * @since 2026-07-21
 */
public class BizTypeCodes {

    private BizTypeCodes() {
    }

    /** bizType 字符串格式正则：{@code ^[A-Z][A-Z0-9]*_\d{1,3}$} */
    private static final String BIZ_TYPE_PATTERN = "^[A-Z][A-Z0-9]*_\\d{1,3}$";

    /**
     * 拼接 bizType 字符串
     *
     * @param appCode 端编码字符串（通常来自 {@code LoginUserHolder.getAppCode()}
     *                或 {@code MenuAppCodeEnum.name()}，如 "PLATFORM" / "APP"）
     * @param bizType 子分类枚举（实现 {@link CodedEnum}）
     * @return 拼接结果，如 {@code "PLATFORM_11"}
     * @throws IllegalArgumentException 当 appCode 为空或 bizType 为 null 时
     */
    public static String of(String appCode, CodedEnum bizType) {
        if (StrUtil.isEmpty(appCode)) {
            throw new IllegalArgumentException("appCode 不能为空");
        }
        if (bizType == null) {
            throw new IllegalArgumentException("bizType 不能为空");
        }
        return appCode + "_" + bizType.getCode();
    }

    /**
     * 从 bizType 字符串提取 appCode 部分
     *
     * @param bizType 完整 bizType，如 {@code "PLATFORM_11"}
     * @return appCode 部分，如 {@code "PLATFORM"}；bizType 为空或不含分隔符时返回 null
     */
    public static String extractAppCode(String bizType) {
        if (StrUtil.isEmpty(bizType)) {
            return null;
        }
        int idx = bizType.indexOf('_');
        return idx > 0 ? bizType.substring(0, idx) : null;
    }

    /**
     * 从 bizType 字符串提取子分类 code 部分
     *
     * @param bizType 完整 bizType，如 {@code "PLATFORM_11"}
     * @return 子分类 code 字符串，如 {@code "11"}；bizType 为空或不含分隔符时返回 null
     */
    public static String extractSubCode(String bizType) {
        if (StrUtil.isEmpty(bizType)) {
            return null;
        }
        int idx = bizType.indexOf('_');
        return idx > 0 && idx < bizType.length() - 1 ? bizType.substring(idx + 1) : null;
    }

    /**
     * 校验 bizType 是否符合 {@code {APP_CODE}_{SUB_CODE}} 格式
     *
     * <p>仅校验字符串格式（appCode 全大写字母+数字、子分类 code 是 1-3 位数字），
     * <b>不校验</b> appCode 是否在 {@code MenuAppCodeEnum} 中定义。</p>
     *
     * @param bizType 待校验字符串
     * @throws IllegalArgumentException bizType 为空或格式不合法
     */
    public static void validate(String bizType) {
        if (StrUtil.isEmpty(bizType)) {
            throw new IllegalArgumentException("bizType 不能为空");
        }
        if (!bizType.matches(BIZ_TYPE_PATTERN)) {
            throw new IllegalArgumentException(
                "bizType 格式不合法: " + bizType
                    + "（应为 {APP_CODE}_{SUB_CODE} 格式，如 PLATFORM_11）"
            );
        }
    }
}