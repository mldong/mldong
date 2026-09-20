package com.mldong.modules.app.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * <p>
 * APP 检查升级 入参（UC-0610，免登录公开端点）
 * </p>
 * 校验口径对齐 goframe/gin/hertz/salvo 参考实现：platform 必填且 ∈ {1,2,3}、versionCode 必填。
 * 校验失败由 GlobalExceptionHandler 的 MethodArgumentNotValidException 统一落成 code=99999999
 * （mldong-framework/mldong-base/.../exception/GlobalExceptionHandler.java:48-69），HTTP 仍为 200。
 *
 * @author mldong
 * @since 2026-09-21
 */
@Data
@Schema(description = "APP检查升级参数")
public class AppVersionCheckParam {

    /**
     * 平台枚举越界时的提示语（与 gencode 无关，单独常量便于跨栈对齐文案口径）
     */
    public static final String PLATFORM_RANGE_MSG = "平台仅支持 1=Android 2=HarmonyOS 3=iOS";

    @Schema(description = "平台(1:Android,2:HarmonyOS,3:iOS)")
    @NotNull(message = "请输入平台")
    @Min(value = 1, message = PLATFORM_RANGE_MSG)
    @Max(value = 3, message = PLATFORM_RANGE_MSG)
    private Integer platform;

    /**
     * 客户端当前版本号，口径 = 蒲公英 buildVersionNo（Android versionCode 为 int32，
     * 契约基准用例即传 2147483647，故用 Integer 而非 Long：本栈 WebMvcConfig 将 Long 序列化为
     * 字符串，出参字段必须是 Integer 才能保持 JSON 数字口径）
     */
    @Schema(description = "客户端当前版本号(buildVersionNo 同口径)")
    @NotNull(message = "请输入当前版本号")
    private Integer versionCode;

    /**
     * 兼容契约保留字段，服务端不消费（对齐 goframe/gin 同名可选入参）
     */
    @Schema(description = "用户ID(可选，服务端不消费)")
    private String userId;
}
