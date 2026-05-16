package com.mldong.modules.sys.controller;

import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.spring.SpringUtil;
import com.mldong.auth.ILoginGranter;
import com.mldong.auth.LoginToken;
import com.mldong.context.constant.ConstantContextHolder;
import com.mldong.exception.ServiceException;
import com.mldong.modules.sys.dto.LoginParam;
import com.mldong.modules.sys.service.AuthService;
import com.mldong.web.QueryParamHolder;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * OAuth2 统一授权控制器
 * 提供通用的 OAuth2 授权入口，支持微信、钉钉、QQ 等第三方 OAuth2 提供商
 * 
 * 使用方式：
 * 1. 实现 ILoginGranter 接口，Bean 名称为 {provider}Granter（如 wxMpGranter、dingtalkGranter）
 * 2. 前端访问 /oauth2/authorize/{provider}?redirect=/home
 * 3. 微信回调 /oauth2/callback/{provider}?code=xxx&state=...
 * 
 * @author mldong
 * @date 2024/01/15
 */
@RestController
@RequestMapping("/oauth2")
@Api(tags = "OAuth2统一授权")
@RequiredArgsConstructor
public class OAuth2AuthController {
    
    private final AuthService authService;
    
    /**
     * OAuth2 授权入口（通用）
     * 
     * @param provider 授权提供商（如 wxMp、dingtalk、qq）
     * @param redirect 授权成功后前端跳转地址
     * @param frontendUrl 可选：指定前端地址（用于多前端场景）
     */
    @GetMapping("/authorize/{provider}")
    @ApiOperation(value = "OAuth2 授权入口")
    public void authorize(
            @PathVariable String provider,
            @RequestParam(required = false, defaultValue = "/") String redirect,
            @RequestParam(required = false) String frontendUrl,
            HttpServletResponse response) throws IOException {
        
        // 获取对应的 Granter
        String granterBeanName = provider + "Granter";
        ILoginGranter granter = SpringUtil.getBean(granterBeanName, ILoginGranter.class);
        
        // 后端回调地址（微信/钉钉等服务器回调到这个地址）
        String serverBaseUrl = ConstantContextHolder.getPlatformApiBaseUrl();
        String redirectUri = serverBaseUrl + "/oauth2/callback/" + provider;
        
        // state 参数传递前端重定向地址
        String state = "/auth/callback?redirect=" + redirect;
        
        // 如果指定了前端地址，加入 state 参数
        if (StrUtil.isNotEmpty(frontendUrl)) {
            state = state + "&frontendUrl=" + java.net.URLEncoder.encode(frontendUrl, "UTF-8");
        }
        
        // 构建授权 URL
        String authorizeUrl = granter.buildAuthorizeUrl(state, redirectUri);
        if (authorizeUrl == null) {
            throw new ServiceException(99999999, "提供商 " + provider + " 不支持 OAuth2 授权");
        }
        
        // 重定向到授权页面
        response.sendRedirect(authorizeUrl);
    }
    
    /**
     * OAuth2 回调处理（通用）
     * 
     * @param provider 授权提供商
     * @param code 授权码
     * @param state 状态参数（包含前端跳转地址）
     */
    @GetMapping("/callback/{provider}")
    @ApiOperation(value = "OAuth2 回调处理")
    public void callback(
            @PathVariable String provider,
            @RequestParam String code,
            @RequestParam(required = false) String state,
            HttpServletResponse response) throws IOException {
        
        // 将 code 放入 QueryParamHolder，供 Granter 使用
        QueryParamHolder.me().set("code", code);
        
        // 构造登录参数
        LoginParam loginParam = new LoginParam();
        loginParam.setGrantType(provider);
        
        // 调用登录服务，生成 token
        LoginToken loginToken = authService.login(loginParam);
        
        // 解析 state 参数，获取前端目标路径
        // 优先使用 state 中指定的前端地址，否则使用配置的全局地址
        String frontendUrl = parseFrontendUrl(state, provider);
        String callbackPath = ConstantContextHolder.getOauth2CallbackPath();
        
        // 构建回调 URL（支持 hash 和 history 两种模式）
        String redirectUrl;
        if (frontendUrl.endsWith("/#") || frontendUrl.endsWith("/#/")) {
            // Hash 模式：frontendUrl 已包含 #
            redirectUrl = frontendUrl + callbackPath;
        } else {
            // History 模式：需要添加 /
            redirectUrl = frontendUrl + "/" + callbackPath;
        }
        
        // 拼接 token 和 redirect 参数
        String targetRedirect = "/"; // 默认首页
        if (StrUtil.isNotEmpty(state)) {
            // 从 state 中提取 redirect 参数
            if (state.contains("redirect=")) {
                int redirectStart = state.indexOf("redirect=") + 9;
                int redirectEnd = state.indexOf("&", redirectStart);
                if (redirectEnd == -1) {
                    redirectEnd = state.length();
                }
                targetRedirect = state.substring(redirectStart, redirectEnd);
            } else {
                targetRedirect = state;
            }
        }
        
        // 构建最终重定向 URL
        redirectUrl = redirectUrl + "?token=" + loginToken.getToken() + 
                     "&redirect=" + targetRedirect;
        
        // 重定向到前端中转页
        response.sendRedirect(redirectUrl);
    }
    
    /**
     * 解析前端地址
     * 支持两种方式：
     * 1. state 参数中包含 frontendUrl（优先级高）
     * 2. 按 provider 从配置中获取（如 FRONTEND_URL_WX_MP）
     * 3. 使用全局默认配置 FRONTEND_URL
     */
    private String parseFrontendUrl(String state, String provider) {
        // 1. 尝试从 state 中获取 frontendUrl
        if (StrUtil.isNotEmpty(state) && state.contains("frontendUrl=")) {
            int startIndex = state.indexOf("frontendUrl=") + 12;
            int endIndex = state.indexOf("&", startIndex);
            if (endIndex == -1) {
                endIndex = state.length();
            }
            String frontendUrl = state.substring(startIndex, endIndex);
            return java.net.URLDecoder.decode(frontendUrl);
        }
        
        // 2. 尝试获取 provider 专属的前端地址（如 FRONTEND_URL_WX_MP）
        // 使用 Hutool 的 StrUtil.toUnderlineCase 将驼峰命名转换为下划线大写
        String providerKey = StrUtil.toUnderlineCase(provider).toUpperCase();
        String providerFrontendUrl = ConstantContextHolder.getSysConfig(
            "FRONTEND_URL_" + providerKey, String.class, false);
        if (StrUtil.isNotEmpty(providerFrontendUrl)) {
            return providerFrontendUrl;
        }
        
        // 3. 使用全局默认前端地址
        return ConstantContextHolder.getFrontendUrl();
    }
}
