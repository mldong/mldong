package com.mldong.modules.sys.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.mldong.modules.sys.entity.Role;
import com.mldong.util.JsonTool;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;
import org.dromara.hutool.json.JSONUtil;

/**
 * <p>
 * 角色
 * </p>
 *
 * @author mldong
 * @since 2023-09-20
 */
@Data
@Schema(name = "RoleVO对象", description = "角色VO")
public class RoleVO extends Role {
    @Schema(description = "自定义数据权限指定的部门ID集合")
    private List<Long> deptIdList;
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
