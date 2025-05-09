package com.mldong.modules.sys.entity;
import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.util.Date;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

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
@Schema(name = "FileInfo对象", description = "文件信息")
public class FileInfo implements Serializable  {

    private static final long serialVersionUID = 1L;

    @Schema(description = "文件信息ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @Schema(description = "文件访问地址")
    private String url;

    @Schema(description = "文件大小，单位字节")
    private Long size;

    @Schema(description = "文件大小，有单位")
    private String sizeInfo;

    @Schema(description = "文件名称")
    private String filename;

    @Schema(description = "原始文件名")
    private String originalFilename;

    @Schema(description = "基础存储路径")
    private String basePath;

    @Schema(description = "存储路径")
    private String path;

    @Schema(description = "文件扩展名")
    private String ext;

    @Schema(description = "MIME类型")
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

    @Schema(description = "创建时间")
    @TableField(fill = FieldFill.INSERT)
    private Date createTime;

    @Schema(description = "创建用户")
    @TableField(fill = FieldFill.INSERT)
    private Long createUser;

    @Schema(description = "更新时间")
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Date updateTime;

    @Schema(description = "更新用户")
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateUser;

}
