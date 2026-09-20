package com.mldong.modules.app.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * <p>
 * APP 检查升级 出参（UC-0610）
 * </p>
 * 字段口径对齐已验证的 Go/Rust 参考实现（goframe/gin/hertz/salvo）：
 * hasUpdate/forceUpdate/versionCode/versionName/downloadUrl 恒存在，
 * fileSize/fileSizeInfo/releaseNotes 为可选字段（无值时省略键，等价 Go 的 omitempty）。
 * ⚠️ fileSize/versionCode 一律用 Integer 而非 Long：本栈 WebMvcConfig 注册了
 * Long→ToStringSerializer（mldong-admin/.../config/WebMvcConfig.java:64-65），
 * 用 Long 会把数字渲染成 JSON 字符串，破坏契约口径。
 *
 * @author mldong
 * @since 2026-09-21
 */
@Data
@Schema(description = "APP检查升级结果")
public class AppVersionCheckVO {

    @Schema(description = "是否有更新")
    private boolean hasUpdate;

    @Schema(description = "是否强制更新")
    private boolean forceUpdate;

    @Schema(description = "最新版本号(蒲公英 buildVersionNo)")
    private Integer versionCode;

    @Schema(description = "最新版本名(蒲公英 buildVersion)")
    private String versionName;

    @Schema(description = "下载直链(带 sig 的时效链接，原样透出，不缓存不入库)")
    private String downloadUrl;

    @Schema(description = "安装包大小(字节)，蒲公英 buildFileSize>0 时才返回")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Integer fileSize;

    @Schema(description = "安装包大小(可读，1 位小数 KB/MB)，与 fileSize 同时出现")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String fileSizeInfo;

    @Schema(description = "更新说明(蒲公英 buildUpdateDescription)")
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private String releaseNotes;
}
