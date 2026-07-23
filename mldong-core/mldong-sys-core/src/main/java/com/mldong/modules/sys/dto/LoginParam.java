package com.mldong.modules.sys.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * @author mldong
 * @date 2022/9/8
 */
@Data
public class LoginParam {
    @Schema(description = "用户名")
    @JsonAlias({"username", "phone", "mobilePhone"})
    private String userName;
    @Schema(description = "密码")
    private String password;
    @Schema(description = "授权类型")
    private String grantType;
}
