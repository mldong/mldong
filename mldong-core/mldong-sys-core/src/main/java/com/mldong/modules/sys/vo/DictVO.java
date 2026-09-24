package com.mldong.modules.sys.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.mldong.modules.sys.entity.Dict;
import com.mldong.util.JsonTool;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.dromara.hutool.json.JSONUtil;

/**
 * <p>
 * 字典
 * </p>
 *
 * @author mldong
 * @since 2023-09-21
 */
@Data
@Schema(name = "DictVO对象", description = "字典VO")
public class DictVO extends Dict {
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
