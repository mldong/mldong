package com.mldong.auth;

import cn.hutool.core.lang.Dict;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.util.*;

/**
 * @author mldong
 * @date 2023/9/20
 */
@Data
@ApiModel(value = "LoginUser对象", description = "登录用户")
public class LoginUser {
    @ApiModelProperty(value = "用户ID")
    private Long id;
    @ApiModelProperty(value = "用户名")
    private String userName;
    @ApiModelProperty(value = "姓名")
    private String realName;
    @ApiModelProperty(value = "昵称")
    private String nickName;
    @ApiModelProperty(value = "管理员类型")
    private Integer adminType;
    @ApiModelProperty(value = "角色ID集合")
    private List<Long> roleIds;
    @ApiModelProperty(value = "角色名称集合")
    private List<String> roleNames = new ArrayList<>();
    @ApiModelProperty(value = "角色标识集合")
    private List<String> roleCodes = new ArrayList<>();
    @ApiModelProperty(value = "角色数据权限")
    private Map<Long,Integer> roleDataScopeMap = new HashMap<>();
    @ApiModelProperty(value = "部门ID")
    private Long deptId;
    @ApiModelProperty(value = "部门名称")
    private String deptName;
    @ApiModelProperty(value = "部门编码")
    private String deptCode;
    @ApiModelProperty(value = "岗位ID")
    private Long postId;
    @ApiModelProperty(value = "岗位名称")
    private String postName;
    @ApiModelProperty(value = "岗位编码")
    private String postCode;;
    @ApiModelProperty(value = "扩展属性")
    private Dict ext = Dict.create();
    private String appCode;
    @ApiModelProperty(value = "是否超级管理员")
    private boolean superAdmin;
    @ApiModelProperty(value = "登录时间戳")
    private Long loginTimestamp;
    @ApiModelProperty(value = "上次登录的时间")
    private Date lastLoginTime;
    @ApiModelProperty(value = "登录ip")
    private String loginIp;
    @ApiModelProperty(value = "登录浏览器")
    private String loginBrowser;
    @ApiModelProperty(value = "用户关联的第三方账号列表")
    private List<String> relThirdAccountTypeList;
    @ApiModelProperty(value = "性别")
    private Integer sex;
    @ApiModelProperty(value = "电话")
    private String tel;
    @ApiModelProperty(value = "手机号")
    private String mobilePhone;
    @ApiModelProperty(value = "头像")
    private String avatar;
    @ApiModelProperty(value = "邮箱")
    private String email;
    @ApiModelProperty(value = "密码是否为默认密码，需强制修改")
    private boolean mustChangePwd;
    @ApiModelProperty(value = "密码是否已过期")
    private boolean pwdExpired;
    @ApiModelProperty(value = "密码即将到期剩余天数")
    private Integer warnExpire;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @ApiModelProperty(value = "登录默认首页（HOME_PATH_CONFIG 规则派生）")
    private String homePath;
}
