package com.mldong.modules.sys.dto;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.mldong.validation.Groups;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
import java.util.List;

/**
 * <p>
 * 用户
 * </p>
 *
 * @author mldong
 * @since 2023-09-20
 */
@Getter
@Setter
@TableName("sys_user")
@Schema(name = "UserParam对象", description = "用户")
public class UserParam implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "用户ID", required = true)
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @NotNull(message = "用户ID不能为空", groups = {Groups.Update.class})
    private Long id;

    @Schema(description = "用户名", required = true)
    @NotBlank(message = "用户名不能为空")
    private String userName;

    @Schema(description = "姓名")
    @NotBlank(message = "姓名不能为空",groups = {ValidInfo.class})
    private String realName;

    @Schema(description = "昵称", required = true)
    private String nickName;

    @Schema(description = "用户头像")
    @NotBlank(message = "用户头像不能为空",groups = {ValidAvatar.class})
    private String avatar;

    @Schema(description = "用户密码")
    @NotBlank(message = "用户密码不能为空",groups = {UpdatePwd.class})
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

    @Schema(description = "所属部门")
    private Long deptId;

    @Schema(description = "所属岗位")
    private Long postId;

    @Schema(description = "备注")
    private String remark;
    @Schema(description = "新密码", required = false)
    @NotBlank(message = "用户新密码不能为空",groups = {UpdatePwd.class})
    private String newPassword;

    public interface UpdatePwd {}

    @Schema(description = "角色ID")
    private List<Long> roleIdList;
    public interface ValidAvatar {}
    public interface ValidInfo {}
}
