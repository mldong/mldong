package com.mldong.modules.sys.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;
import lombok.Setter;

import javax.validation.constraints.NotNull;
import java.io.Serializable;

/**
 * <p>
 * 受控文件下载入参（2026-12-04 案卷 §4：fileInfoId 为主，bizType/bizId 仅透传供审计与消费方定位）
 * </p>
 *
 * @author mldong
 * @since 2026-12-04
 */
@Getter
@Setter
@ApiModel(value = "FileInfoDownloadParam对象", description = "受控文件下载参数")
public class FileInfoDownloadParam implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "文件信息ID", required = true)
    @NotNull(message = "文件信息ID不能为空")
    private Long fileInfoId;

    @ApiModelProperty(value = "业务类型，框架仅透传")
    private String bizType;

    @ApiModelProperty(value = "业务主键，框架仅透传")
    private String bizId;
}
