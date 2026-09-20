package com.mldong.modules.app.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;

/**
 * <p>
 * APP 检查升级 视图对象（UC-0610，契约对齐 goframe/gin 的 AppVersionCheckVO）
 * </p>
 * <p>
 * 语义：<b>外层 data 为 null 即“无更新”</b>（data 键由 CommonResult 信封保证恒存在）；
 * fileSize / fileSizeInfo / releaseNotes 为可选字段，缺失时不出键（对齐 Go 侧 omitempty）。
 * </p>
 *
 * @author mldong
 * @since 2026-09-20
 */
@Data
@ApiModel(value = "AppVersionCheckVO对象", description = "APP 检查升级结果（data 为 null 即无更新）")
public class AppVersionCheckVO implements Serializable {
    private static final long serialVersionUID = 1L;

    @ApiModelProperty("是否有更新")
    private boolean hasUpdate;

    @ApiModelProperty("是否强制更新")
    private boolean forceUpdate;

    @ApiModelProperty("最新版本号（蒲公英 buildVersionNo）")
    private Integer versionCode;

    @ApiModelProperty("最新版本名")
    private String versionName;

    @ApiModelProperty("下载直链（蒲公英带 sig 的时效签名链接，原样透出不缓存）")
    private String downloadUrl;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @ApiModelProperty("安装包大小（字节；int32 内，超限时只给 fileSizeInfo）")
    private Integer fileSize;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @ApiModelProperty("安装包大小（可读，1 位小数 KB/MB）")
    private String fileSizeInfo;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @ApiModelProperty("更新说明")
    private String releaseNotes;
}
