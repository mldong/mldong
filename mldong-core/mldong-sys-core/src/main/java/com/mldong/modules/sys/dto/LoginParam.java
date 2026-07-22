package com.mldong.modules.sys.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * @author mldong
 * @date 2022/9/8
 */
@Data
public class LoginParam {
    @ApiModelProperty(value = "用户名/手机号")
    @JsonAlias({"username", "phone", "mobilePhone"})
    private String userName;
    @ApiModelProperty(value = "密码/短信验证码")
    private String password;
    @ApiModelProperty(value = "授权类型")
    private String grantType;
}
