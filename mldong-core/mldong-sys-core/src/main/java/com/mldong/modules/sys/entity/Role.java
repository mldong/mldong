package com.mldong.modules.sys.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.util.Date;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

/**
 * <p>
 * 角色
 * </p>
 *
 * @author mldong
 * @since 2025-06-17
 */
@Getter
@Setter
@TableName("sys_role")
@Schema(name = "Role", description = "角色")
public class Role implements Serializable  {

    private static final long serialVersionUID = 1L;

    @Schema(description = "角色ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @Schema(description = "应用编码")
    private String appCode;

    @Schema(description = "角色名称")
    private String name;

    @Schema(description = "唯一编码")
    private String code;

    @Schema(description = "排序")
    private Long sort;

    @Schema(description = "角色类型<sys_role_type>")
    private Integer roleType;

    @Schema(description = "是否启用")
    private Integer enabled;

    @Schema(description = "数据范围(`1: 全部数据权限; 2: 自定义数据权限; 3: 本部门数据权限; 4: 本部门及以下部门权限; 5: 仅本人数据权限`)")
    private Integer dataScope;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "扩展字段JSON")
    private String variable;

    @Schema(description = "创建时间")
    @TableField(fill = FieldFill.INSERT)
    private Date createTime;

    @Schema(description = "创建用户")
    @TableField(fill = FieldFill.INSERT)
    private Long createUser;

    @Schema(description = "更新时间")
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Date updateTime;

    @Schema(description = "更新用户")
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateUser;

    @Schema(description = "是否删除")
    @TableField(fill = FieldFill.INSERT)
    @TableLogic
    private Integer isDeleted;
}
