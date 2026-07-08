package com.mldong.modules.dev.dto;
import cn.hutool.core.lang.Dict;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import jakarta.validation.constraints.*;
import com.mldong.validation.Groups;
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
@Schema(name = "SchemaFieldParam对象", description = "模型字段")
public class SchemaFieldParam implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键", required = true)
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @NotNull(message = "主键不能为空", groups = {Groups.Update.class})
    private Long id;

    @Schema(description = "所属模型", required = true)
    @NotNull(message = "所属模型不能为空")
    private Long schemaId;

    @Schema(description = "字段名称", required = true)
    @NotBlank(message = "字段名称不能为空")
    private String fieldName;

    @Schema(description = "字段注释", required = true)
    @NotBlank(message = "字段注释不能为空")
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
    @Schema(description = "扩展属性JSON对象")
    private Dict ext;

}
