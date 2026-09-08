package com.mldong.modules.dev.vo;

import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import com.mldong.modules.dev.entity.Schema;
import com.mldong.util.JsonTool;
import lombok.Data;
import org.dromara.hutool.core.map.Dict;
import org.dromara.hutool.json.JSONObject;
import org.dromara.hutool.json.JSONUtil;

import java.util.List;

/**
 * <p>
 * 数据模型
 * </p>
 *
 * @author mldong
 * @since 2024-01-17
 */
@Data
@io.swagger.v3.oas.annotations.media.Schema(name = "SchemaVO对象", description = "数据模型VO")
public class SchemaVO extends Schema {
    @io.swagger.v3.oas.annotations.media.Schema(description = "模块名")
    private String moduleName;
    @io.swagger.v3.oas.annotations.media.Schema(description = "小驼峰")
    private String tableCamelName;
    @io.swagger.v3.oas.annotations.media.Schema(description = "类名")
    private String className;
    @io.swagger.v3.oas.annotations.media.Schema(description = "列信息")
    private List<SchemaFieldVO> columns;
    @io.swagger.v3.oas.annotations.media.Schema(description = "扩展属性")
    private Dict ext;
    @io.swagger.v3.oas.annotations.media.Schema(description = "模型分组")
    private SchemaGroupVO schemaGroup;
    public Dict getExt() {
        if(StrUtil.isNotBlank(getVariable()) && JSONUtil.isTypeJSON(getVariable())) {
            ext = JsonTool.fromJson(getVariable(), Dict.class);
        }
        if(ObjectUtil.isNull(ext)) {
            ext = Dict.of();
        }
        return ext;
    }

    public String getModuleName() {
        String tableName = getTableName();
        if(!tableName.contains("_")){
            return "";
        }
        return tableName.substring(0,tableName.indexOf("_"));
    }

    public String getTableCamelName() {
        String tableName = getTableName();
        if(StrUtil.isEmpty(tableName)) return tableName;
        String removePrefix = tableName.replace(getModuleName() + "_","");
        return StrUtil.toCamelCase(removePrefix);
    }

    public String getClassName() {
        String tableCamelName = getTableCamelName();
        return StrUtil.upperFirst(tableCamelName);
    }
}
