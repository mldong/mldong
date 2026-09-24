package com.mldong.modules.sys.vo;

import cn.hutool.json.JSONUtil;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.annotations.ApiModelProperty;
import com.mldong.modules.sys.entity.Post;
import io.swagger.annotations.ApiModel;
import lombok.Data;

/**
 * <p>
 * 岗位
 * </p>
 *
 * @author mldong
 * @since 2023-09-20
 */
@Data
@ApiModel(value = "PostVO对象", description = "岗位VO")
public class PostVO extends Post {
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
