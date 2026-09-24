package com.mldong.modules.dev.vo;

import cn.hutool.json.JSONUtil;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.mldong.modules.dev.entity.Schema;
import com.mldong.modules.dev.entity.SchemaGroup;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.util.List;

/**
 * <p>
 * 模型分组
 * </p>
 *
 * @author mldong
 * @since 2024-01-17
 */
@Data
@ApiModel(value = "SchemaGroupVO对象", description = "模型分组VO")
public class SchemaGroupVO extends SchemaGroup {
    @ApiModelProperty("模型列表")
    private List<SchemaVO> schemaList;
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    @ApiModelProperty(value = "扩展字段")
    private cn.hutool.core.lang.Dict ext = cn.hutool.core.lang.Dict.create();

    public cn.hutool.core.lang.Dict getExt() {
        String variable = getVariable();
        if (JSONUtil.isTypeJSONObject(variable)) {
            this.ext = JSONUtil.toBean(variable, cn.hutool.core.lang.Dict.class);
        }
        return this.ext;
    }

}
