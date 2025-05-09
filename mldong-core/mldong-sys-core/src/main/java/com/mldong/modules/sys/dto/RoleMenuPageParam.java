package com.mldong.modules.sys.dto;


import com.mldong.base.PageParam;
import com.mldong.modules.sys.entity.RoleMenu;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * <p>
 * r_角色菜单关系
 * </p>
 *
 * @author mldong
 * @since 2022-09-08
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Schema(name="RoleMenuPageParam对象", description="r_角色菜单关系分页参数实体类")
public class RoleMenuPageParam extends PageParam<RoleMenu> {
    @Schema(description = "角色ID")
    private Long roleId;
}