package com.mldong.modules.sys.vo;

import cn.hutool.json.JSONUtil;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.mldong.modules.sys.entity.Dict;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.util.List;

/**
 * <p>
 * 字典
 * </p>
 *
 * @author mldong
 * @since 2023-09-21
 */
@Data
@ApiModel(value = "DictVO对象", description = "字典VO")
public class DictVO extends Dict {
    @ApiModelProperty(value = "字典项")
    private List<DictItemVO> dictItemList;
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
