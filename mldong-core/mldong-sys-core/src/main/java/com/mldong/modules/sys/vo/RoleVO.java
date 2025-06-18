package com.mldong.modules.sys.vo;

import com.mldong.modules.sys.entity.Role;
import io.swagger.v3.oas.annotations.media.Schema;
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
@Schema(name = "RoleVO对象", description = "角色VO")
public class RoleVO extends Role {
    @Schema(description = "自定义数据权限指定的部门ID集合")
    private List<Long> deptIdList;
}
