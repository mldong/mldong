package com.mldong.modules.sys.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import cn.hutool.core.lang.Dict;
import com.mldong.auth.LoginToken;
import com.mldong.auth.LoginUser;
import com.mldong.auth.err.AuthErrEnum;
import com.mldong.base.CommonResult;
import com.mldong.exception.ServiceException;
import com.mldong.modules.sys.dto.LoginParam;
import com.mldong.modules.sys.service.AuthService;
import com.mldong.sso.SsoTicketResult;
import com.mldong.sso.SsoTicketService;
import com.mldong.web.LoginUserHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 单点登录接口
 */
@RestController
@Tag(name = "单点登录")
@RequiredArgsConstructor
public class SsoController {
    private final SsoTicketService ssoTicketService;
    private final AuthService authService;

    @PostMapping("/sys/sso/ticket")
    @Operation(summary = "获取单点登录票据与跳转地址")
    public CommonResult<SsoTicketResult> ticket(@RequestBody Dict param) {
        LoginUser loginUser = LoginUserHolder.me();
        if (loginUser == null) {
            ServiceException.throwBiz(AuthErrEnum.TOKEN_NOT_EXIST);
        }
        String target = param == null ? null : param.getStr("target");
        String redirect = param == null ? null : param.getStr("redirect");
        return CommonResult.data(ssoTicketService.issueTicket(loginUser, target, redirect));
    }

    @SaIgnore
    @PostMapping("/sys/sso/exchange")
    @Operation(summary = "单点登录票据换票登录")
    public CommonResult<LoginToken> exchange(@RequestBody(required = false) Dict param) {
        LoginParam loginParam = new LoginParam();
        loginParam.setGrantType("sso");
        return CommonResult.data(authService.login(loginParam));
    }
}
