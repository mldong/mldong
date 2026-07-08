package com.mldong.modules.dev.dto;

import cn.hutool.core.lang.Dict;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.mldong.validation.Groups;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.Getter;
import lombok.Setter;

import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
import java.util.List;
/**
 * <p>
 * 数据模型
 * </p>
 *
 * @author mldong
 * @since 2024-01-17
 */
@Getter
@Setter
@TableName("dev_schema")
@Schema(name = "SchemaParam对象", description = "数据模型")
public class SchemaParam implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键", required = true)
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @NotNull(message = "主键不能为空", groups = {Groups.Update.class,UpdateListKeys.class,UpdateSearchFormKeys.class})
    private Long id;

    @Schema(description = "所属分组")
    private Long schemaGroupId;

    @Schema(description = "表名称", required = true)
    @NotBlank(message = "表名称不能为空")
    private String tableName;

    @Schema(description = "表注释", required = true)
    @NotBlank(message = "表注释不能为空")
    private String remark;

    @Schema(description = "额外说明")
    private String otherRemark;

    @Schema(description = "表类型")
    private Integer tableType;

    @Schema(description = "表单类型")
    private Integer formType;

    @Schema(description = "是否树")
    private Integer isTree;

    @Schema(description = "排序")
    private Long sort;

    @Schema(description = "图标")
    private String icon;

    @Schema(description = "搜索表单key，可用于排序")
    private String searchFormKeys;

    @Schema(description = "列表key，可用于排序")
    private String listKeys;

    @Schema(description = "扩展属性JSON")
    private String variable;
    @Schema(description = "扩展属性JSON对象")
    private Dict ext;

    @Schema(description = "表集合")
    @NotEmpty(message = "表名称列表不能为空",groups = ImportSchema.class)
    private List<String> tableNames;
    @Schema(description = "列集合")
    private List<SchemaFieldParam> columns;
    public interface ImportSchema {}
    public interface UpdateListKeys {}
    public interface UpdateSearchFormKeys {}

}
