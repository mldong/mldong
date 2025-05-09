package com.mldong.modules.dev.entity;
import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.util.Date;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

/**
 * <p>
 * 模型字段
 * </p>
 *
 * @author mldong
 * @since 2024-01-17
 */
@Getter
@Setter
@TableName("dev_schema_field")
@Schema(name = "SchemaField对象", description = "模型字段")
public class SchemaField implements Serializable  {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @Schema(description = "所属模型")
    private Long schemaId;

    @Schema(description = "字段名称")
    private String fieldName;

    @Schema(description = "字段注释")
    private String remark;

    @Schema(description = "字段长度")
    private Integer fieldSize;

    @Schema(description = "数据类型")
    private String dataType;

    @Schema(description = "是否主键")
    private Integer isPrimary;

    @Schema(description = "允许为空")
    private Integer nullable;

    @Schema(description = "默认值")
    private String defaultValue;

    @Schema(description = "表单组件")
    private String component;

    @Schema(description = "排序")
    private Long sort;

    @Schema(description = "扩展属性JSON")
    private String variable;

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

    @Schema(description = "是否删除")
    @TableField(fill = FieldFill.INSERT)
    // @TableLogic
    private Integer isDeleted;

}
