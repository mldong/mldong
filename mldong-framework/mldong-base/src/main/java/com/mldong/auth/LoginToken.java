package com.mldong.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.io.Serializable;

/**
 * @author mldong
 * @date 2023/9/22
 */
@Data
@Schema(name = "LoginToken对象", description = "登录Token")
@Builder
public class LoginToken implements Serializable {
    @Schema(description = "用户ID")
    private Long userId;
    @Schema(description = "用户访问凭证")
    private String token;
    @Schema(description = "刷新凭证（UC-0113 全量轮转，/sys/refreshToken 换新凭证对）")
    private String refreshToken;
}
