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
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

/**
 * <p>
 * 用户
 * </p>
 *
 * @author mldong
 * @since 2023-09-21
 */
@Getter
@Setter
@TableName("sys_user")
@Schema(name = "User对象", description = "用户")
public class User implements Serializable  {

    private static final long serialVersionUID = 1L;

    @Schema(description = "用户ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @Schema(description = "用户名")
    private String userName;

    @Schema(description = "姓名")
    private String realName;

    @Schema(description = "昵称")
    private String nickName;

    @Schema(description = "用户头像")
    private String avatar;

    @Schema(description = "用户密码")
    private String password;

    @Schema(description = "密码加盐")
    private String salt;

    @Schema(description = "手机号")
    private String mobilePhone;

    @Schema(description = "联系电话")
    private String tel;

    @Schema(description = "邮箱")
    private String email;

    @Schema(description = "管理员类型<sys_admin_type>")
    private Integer adminType;

    @Schema(description = "性别<sys_sex>")
    private Integer sex;

    @Schema(description = "是否锁定")
    private Integer isLocked;

    @Schema(description = "密码最近修改时间")
    private Date pwdUpdateTime;

    @Schema(description = "连续登录失败次数")
    private Integer pwdErrorCount;

    @Schema(description = "失败锁定截止时间")
    private Date pwdLockTime;

    @Schema(description = "所属部门")
    private Long deptId;

    @Schema(description = "所属岗位")
    private Long postId;

    @Schema(description = "备注")
    private String remark;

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
