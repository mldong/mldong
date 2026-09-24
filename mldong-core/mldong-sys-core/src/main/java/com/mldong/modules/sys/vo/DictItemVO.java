package com.mldong.modules.sys.vo;

import cn.hutool.json.JSONUtil;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.annotations.ApiModelProperty;
import com.mldong.modules.sys.entity.DictItem;
import io.swagger.annotations.ApiModel;
import lombok.Data;

/**
 * <p>
 * 字典项
 * </p>
 *
 * @author mldong
 * @since 2023-09-21
 */
@Data
@ApiModel(value = "DictItemVO对象", description = "字典项VO")
public class DictItemVO extends DictItem {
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
