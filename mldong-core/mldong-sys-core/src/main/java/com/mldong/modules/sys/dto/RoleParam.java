package com.mldong.modules.sys.dto;
import cn.hutool.core.lang.Dict;
import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.util.List;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;
import lombok.Setter;
import javax.validation.constraints.*;
import com.mldong.validation.Groups;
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
@ApiModel(value = "RoleParam对象", description = "角色")
public class RoleParam implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "角色ID", required = true)
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @NotNull(message = "角色ID不能为空", groups = {Groups.Update.class,GrantDataScope.class})
    private Long id;

    @ApiModelProperty(value = "应用编码")
    private String appCode;

    @ApiModelProperty(value = "角色名称", required = true)
    @NotBlank(message = "角色名称不能为空")
    private String name;

    @ApiModelProperty(value = "唯一编码")
    private String code;
    @ApiModelProperty("排序")
    private Long sort;
    @ApiModelProperty(value = "角色类型<sys_role_type>")
    private Integer roleType;
    @ApiModelProperty(value = "是否启用", required = true)
    @NotNull(message = "是否启用不能为空")
    private Integer enabled;
    @ApiModelProperty("数据范围(`1: 全部数据权限; 2: 自定义数据权限; 3: 本部门数据权限; 4: 本部门及以下部门权限; 5: 仅本人数据权限`)")
    private Integer dataScope;
    @ApiModelProperty(value = "备注")
    private String remark;
    @ApiModelProperty("自定义数据权限指定的部门ID集合")
    private List<Long> deptIdList;
    public interface GrantDataScope{

    }

    @ApiModelProperty(value = "扩展字段")
    private Dict ext = Dict.create();

}
