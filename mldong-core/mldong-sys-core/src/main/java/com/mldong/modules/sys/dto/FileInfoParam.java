package com.mldong.modules.sys.dto;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.mldong.validation.Groups;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
/**
 * <p>
 * 文件信息
 * </p>
 *
 * @author mldong
 * @since 2024-02-23
 */
@Getter
@Setter
@TableName("sys_file_info")
@Schema(name = "FileInfoParam对象", description = "文件信息")
public class FileInfoParam implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "文件信息ID", required = true)
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @NotNull(message = "文件信息ID不能为空", groups = {Groups.Update.class})
    private Long id;

    @Schema(description = "文件访问地址", required = true)
    @NotBlank(message = "文件访问地址不能为空")
    private String url;

    @Schema(description = "文件大小，单位字节")
    @NotNull(message = "文件大小不能为空", groups = {InitiateMultipartUpload.class})
    private Long size;

    @Schema(description = "文件大小，有单位")
    private String sizeInfo;

    @Schema(description = "文件名称")
    private String filename;

    @Schema(description = "原始文件名")
    @NotBlank(message = "原始文件名不能为空", groups = {InitiateMultipartUpload.class})
    private String originalFilename;

    @Schema(description = "基础存储路径")
    private String basePath;

    @Schema(description = "存储路径")
    private String path;

    @Schema(description = "文件扩展名")
    private String ext;

    @Schema(description = "MIME类型")
    @NotBlank(message = "MIME类型不能为空", groups = {InitiateMultipartUpload.class})
    private String contentType;

    @Schema(description = "存储平台")
    private String platform;

    @Schema(description = "缩略图访问路径")
    private String thUrl;

    @Schema(description = "缩略图大小，单位字节")
    private String thFilename;

    @Schema(description = "缩略图大小，单位字节")
    private Long thSize;

    @Schema(description = "缩略图大小，有单位")
    private String thSizeInfo;

    @Schema(description = "缩略图MIME类型")
    private String thContentType;

    @Schema(description = "文件所属对象id")
    private String objectId;

    @Schema(description = "文件所属对象类型，例如用户头像，评价图片")
    private String objectType;

    @Schema(description = "附加属性")
    private String attr;
    public interface InitiateMultipartUpload{}
    @Schema(description = "文件信息ID")
    @NotNull(message = "文件信息ID不能为空", groups = {FileInfoId.class})
    private Long fileInfoId;
    public interface FileInfoId{}


}
