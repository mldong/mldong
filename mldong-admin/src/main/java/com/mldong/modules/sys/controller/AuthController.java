package com.mldong.modules.sys.controller;


import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaIgnore;
import cn.hutool.core.lang.Dict;
import com.mldong.auth.LoginUser;
import com.mldong.base.CommonResult;
import com.mldong.captcha.CaptchaManager;
import com.mldong.captcha.CaptchaParam;
import com.mldong.context.constant.ConstantContextHolder;
import com.mldong.modules.sys.dto.LoginParam;
import com.mldong.modules.sys.enums.err.SysErrEnum;
import com.mldong.modules.sys.service.AuthService;
import com.mldong.util.HttpServletUtil;
import com.mldong.web.LoginUserHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.dromara.hutool.core.text.StrUtil;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * <p>
 * 权限 前端控制器
 * </p>
 *
 * @author mldong
 * @since 2023-09-20
 */
@RestController
@Tag(name = "授权管理")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;
    private final CaptchaManager captchaManager;
    @PostMapping("/sys/login")
    @Operation(summary = "登录")
    public CommonResult<?> login(@RequestBody @Validated LoginParam param) {
        return CommonResult.data(authService.login(param));
    }
    @PostMapping("/sys/logout")
    @Operation(summary = "退出")
    public CommonResult<?> logout(@RequestHeader(name = "Authorization", required = false) String authorization) {
        if(StrUtil.isNotEmpty( authorization)){
            String token = authorization.replace("Bearer ","");
            authService.logout(token);
        }
        return CommonResult.ok();
    }
    @PostMapping("/sys/refreshToken")
    @Operation(summary = "刷新token（UC-0113 全量轮转，公开端点）")
    public CommonResult<?> refreshToken(@RequestBody Dict dict) {
        return CommonResult.data(authService.refreshToken(dict.getStr("refreshToken")));
    }
    @PostMapping("/sys/playUser")
    @Operation(summary = "扮演用户")
    @SaCheckPermission("sys:playUser")
    public CommonResult<?> playUser(@RequestBody Dict dict) {
        Long userId = dict.getLong("userId");
        return CommonResult.data(authService.playUser(userId));
    }
    @PostMapping("/sys/unPlayUser")
    @Operation(summary = "退出扮演用户")
    public CommonResult<?> unPlayUser() {
        return CommonResult.data(authService.unPlayUser());
    }
    @PostMapping("/sys/captcha")
    @Operation(summary = "图片验证码")
    public CommonResult<?> captcha(@RequestBody CaptchaParam param) {
        return CommonResult.data(captchaManager.create(param));
    }
    @PostMapping("/sys/getCaptchaOpenFlag")
    @Operation(summary = "获取登录图片验证码是否启用标识")
    public CommonResult<?> getCaptchaOpenFlag() {
        Dict dict = Dict.create();
        dict.put("flag", ConstantContextHolder.getCaptchaOpenFlag());
        return CommonResult.data(dict);
    }
    @PostMapping("/sys/relThirdAccountByCode")
    @Operation(summary = "登录状态下关联第三方账号")
    public CommonResult<?> relThirdAccountByCode(@RequestBody Dict dict) {
        LoginUser loginUser = LoginUserHolder.me();
        Long userId = loginUser.getId();
        String code = dict.getStr("code");
        String relType = dict.getStr("relType");
        authService.relThirdAccountByCode(userId,code,relType);
        return CommonResult.ok();
    }
    @PostMapping("/sys/unRelThirdAccount")
    @Operation(summary = "登录状态取消关联第三方账号")
    public CommonResult<?> unRefThirdAccount(@RequestBody Dict dict) {
        LoginUser loginUser = LoginUserHolder.me();
        Long userId = loginUser.getId();
        String relType = dict.getStr("relType");
        authService.unRelThirdAccount(userId,relType);
        return CommonResult.ok();
    }
    @PostMapping("/sys/getSm2PublicKey")
    @Operation(summary="获取sm2加密公钥")
    @SaIgnore
    public CommonResult<?> getSm2PublicKey() {
        boolean flag = ConstantContextHolder.getSm2OpenFlag();
        String publicKey = "";
        if (flag) {
            publicKey = ConstantContextHolder.getSm2PublicKey();
        }
        Dict dict = Dict.create();
        dict.put("publicKey", publicKey);
        return CommonResult.data(dict);
    }
}
