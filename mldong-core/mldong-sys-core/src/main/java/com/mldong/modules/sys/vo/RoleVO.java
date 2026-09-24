package com.mldong.modules.sys.vo;

import cn.hutool.json.JSONUtil;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.mldong.modules.sys.entity.Role;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.util.List;

/**
 * <p>
 * 角色
 * </p>
 *
 * @author mldong
 * @since 2023-09-20
 */
@Data
@ApiModel(value = "RoleVO对象", description = "角色VO")
public class RoleVO extends Role {
    @ApiModelProperty("自定义数据权限指定的部门ID集合")
    private List<Long> deptIdList;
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
