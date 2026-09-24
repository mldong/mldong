package com.mldong.modules.dev.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.mldong.modules.dev.entity.SchemaGroup;
import com.mldong.util.JsonTool;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;
import org.dromara.hutool.json.JSONUtil;

/**
 * <p>
 * 模型分组
 * </p>
 *
 * @author mldong
 * @since 2024-01-17
 */
@Data
@io.swagger.v3.oas.annotations.media.Schema(name = "SchemaGroupVO对象", description = "模型分组VO")
public class SchemaGroupVO extends SchemaGroup {
    @io.swagger.v3.oas.annotations.media.Schema(description = "模型列表")
    private List<SchemaVO> schemaList;
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    @Schema(description = "扩展参数")
    private cn.hutool.core.lang.Dict ext = cn.hutool.core.lang.Dict.create();

    public cn.hutool.core.lang.Dict getExt() {
        if (JSONUtil.isTypeJSONObject(getVariable())) {
            this.ext = JsonTool.fromJson(getVariable(), cn.hutool.core.lang.Dict.class);
        }
        return this.ext;
    }

}
