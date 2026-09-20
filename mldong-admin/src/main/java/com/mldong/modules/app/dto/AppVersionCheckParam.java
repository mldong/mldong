package com.mldong.modules.app.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;
import lombok.Setter;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;
import java.io.Serializable;

/**
 * <p>
 * APP 检查升级 入参（UC-0610，免登录）
 * </p>
 * <p>
 * 校验注解由 {@link com.mldong.exception.GlobalExceptionHandler} 的
 * {@code MethodArgumentNotValidException} 分支统一映射为 code=99999999 + HTTP 200，
 * 不引入新错误码。
 * </p>
 *
 * @author mldong
 * @since 2026-09-20
 */
@Getter
@Setter
@ApiModel(value = "AppVersionCheckParam对象", description = "APP 检查升级入参")
public class AppVersionCheckParam implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * 平台：1=Android 2=HarmonyOS 3=iOS（新增平台需与 AppVersionService 的 appKey 字典同步）
     */
    @ApiModelProperty(value = "平台：1=Android 2=HarmonyOS 3=iOS", required = true)
    @NotNull(message = "请输入平台")
    @Min(value = 1, message = "平台仅支持 1=Android 2=HarmonyOS 3=iOS")
    @Max(value = 3, message = "平台仅支持 1=Android 2=HarmonyOS 3=iOS")
    private Integer platform;

    /**
     * 客户端当前版本号（口径对齐蒲公英 buildVersionNo，非 buildBuildVersion）
     */
    @ApiModelProperty(value = "客户端当前版本号", required = true)
    @NotNull(message = "请输入当前版本号")
    @Min(value = 1, message = "请输入当前版本号")
    private Integer versionCode;

    /**
     * 用户ID：契约兼容字段，服务端不消费
     */
    @ApiModelProperty("用户ID（可选，兼容契约保留，服务端不消费）")
    private String userId;
}
