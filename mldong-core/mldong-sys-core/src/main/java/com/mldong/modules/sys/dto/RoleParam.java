package com.mldong.modules.sys.dto;

import cn.hutool.core.lang.Dict;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.mldong.validation.Groups;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
import java.util.List;

/**
 * <p>
 * 角色
 * </p>
 *
 * @author mldong
 * @since 2023-09-20
 */
@Getter
@Setter
@TableName("sys_role")
@Schema(name = "RoleParam对象", description = "角色")
public class RoleParam implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "角色ID", required = true)
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @NotNull(message = "角色ID不能为空", groups = {Groups.Update.class,GrantDataScope.class})
    private Long id;

    @Schema(description = "应用编码")
    private String appCode;

    @Schema(description = "角色名称", required = true)
    @NotBlank(message = "角色名称不能为空")
    private String name;

    @Schema(description = "唯一编码")
    private String code;
    @Schema(description = "排序")
    private Long sort;
    @Schema(description = "角色类型<sys_role_type>")
    private Integer roleType;

    @Schema(description = "是否启用", required = true)
    @NotNull(message = "是否启用不能为空")
    private Integer enabled;
    @Schema(description = "数据范围(`1: 全部数据权限; 2: 自定义数据权限; 3: 本部门数据权限; 4: 本部门及以下部门权限; 5: 仅本人数据权限`)")
    private Integer dataScope;
    @Schema(description = "备注")
    private String remark;
    @Schema(description = "自定义数据权限指定的部门ID集合")
    private List<Long> deptIdList;
    public interface GrantDataScope{

    }

    @Schema(description = "扩展参数")
    private Dict ext = Dict.create();

}
