package com.mldong.auth;

import cn.hutool.core.lang.Dict;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.*;

/**
 * @author mldong
 * @date 2023/9/20
 */
@Data
@Schema(name = "LoginUser对象", description = "登录用户")
public class LoginUser {
    @Schema(description = "用户ID")
    private Long id;
    @Schema(description = "用户名")
    private String userName;
    @Schema(description = "姓名")
    private String realName;
    @Schema(description = "昵称")
    private String nickName;
    @Schema(description = "管理员类型")
    private Integer adminType;
    @Schema(description = "角色ID集合")
    private List<Long> roleIds;
    @Schema(description = "角色名称集合")
    private List<String> roleNames = new ArrayList<>();
    @Schema(description = "角色标识集合")
    private List<String> roleCodes = new ArrayList<>();
    @Schema(description = "角色数据权限")
    private Map<Long,Integer> roleDataScopeMap = new HashMap<>();
    @Schema(description = "部门ID")
    private Long deptId;
    @Schema(description = "部门名称")
    private String deptName;
    @Schema(description = "部门编码")
    private String deptCode;
    @Schema(description = "岗位ID")
    private Long postId;
    @Schema(description = "岗位名称")
    private String postName;
    @Schema(description = "岗位编码")
    private String postCode;
    @Schema(description = "扩展信息")
    private Dict ext = Dict.create();
    private String appCode;
    @Schema(description = "是否超级管理员")
    private boolean superAdmin;
    @Schema(description = "登录时间戳")
    private Long loginTimestamp;
    @Schema(description = "上次登录的时间")
    private Date lastLoginTime;
    @Schema(description = "登录ip")
    private String loginIp;
    @Schema(description = "登录浏览器")
    private String loginBrowser;
    @Schema(description = "用户关联的第三方账号列表")
    private List<String> relThirdAccountTypeList;
    @Schema(description = "性别")
    private Integer sex;
    @Schema(description = "电话")
    private String tel;
    @Schema(description = "手机号")
    private String mobilePhone;
    @Schema(description = "头像")
    private String avatar;
    @Schema(description = "邮箱")
    private String email;
    @Schema(description = "密码是否为默认密码，需强制修改")
    private boolean mustChangePwd;
    @Schema(description = "密码是否已过期")
    private boolean pwdExpired;
    @Schema(description = "密码即将到期剩余天数")
    private Integer warnExpire;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Schema(description = "登录默认首页（HOME_PATH_CONFIG 规则派生）")
    private String homePath;
}
