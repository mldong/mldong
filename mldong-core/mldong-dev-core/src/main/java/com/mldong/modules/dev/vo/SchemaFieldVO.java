package com.mldong.modules.dev.vo;

import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import com.mldong.modules.dev.entity.SchemaField;
import com.mldong.util.JsonTool;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.dromara.hutool.core.map.Dict;
import org.dromara.hutool.json.JSONUtil;

/**
 * <p>
 * 模型字段
 * </p>
 *
 * @author mldong
 * @since 2024-01-17
 */
@Data
@Schema(name = "SchemaFieldVO对象", description = "模型字段VO")
public class SchemaFieldVO extends SchemaField {
    @Schema(description = "小驼峰")
    private String fieldCamelName;
    @Schema(description = "扩展属性")
    private Dict ext;
    @Schema(description = "列表字段排序")
    private Integer listSort;
    @Schema(description = "搜索字段排序")
    private Integer searchSort;
    public Dict getExt() {
        if(StrUtil.isNotBlank(getVariable()) && JSONUtil.isTypeJSON(getVariable())) {
            ext = JsonTool.fromJson(getVariable(),  Dict.class);
        }
        if(ObjectUtil.isNull(ext)) {
            ext = Dict.of();
        }
        return ext;
    }
    public String getFieldCamelName() {
        String fieldName = getFieldName();
        if(StrUtil.isEmpty(fieldName)) return fieldName;
        return StrUtil.toCamelCase(fieldName);
    }
}
