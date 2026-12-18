package com.mldong.auth;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Builder;
import lombok.Data;

import java.io.Serializable;

/**
 * @author mldong
 * @date 2023/9/22
 */
@Data
@ApiModel(value = "LoginToken对象", description = "登录Token")
@Builder
public class LoginToken implements Serializable {
    @ApiModelProperty(value = "用户ID")
    private Long userId;
    @ApiModelProperty(value = "用户访问凭证")
    private String token;
    @ApiModelProperty(value = "刷新凭证（UC-0113 全量轮转，/sys/refreshToken 换新凭证对）")
    private String refreshToken;
    @Builder.Default
    @ApiModelProperty(value = "密码是否为默认密码，需强制修改")
    private boolean mustChangePwd = false;
    @Builder.Default
    @ApiModelProperty(value = "密码是否已过期")
    private boolean pwdExpired = false;
    @ApiModelProperty(value = "密码即将到期剩余天数")
    private Integer warnExpire;
}
