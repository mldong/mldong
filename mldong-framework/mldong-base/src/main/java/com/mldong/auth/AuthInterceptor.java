package com.mldong.auth;

import java.util.List;

import org.dromara.hutool.extra.spring.SpringUtil;
import org.springframework.core.env.Environment;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.method.HandlerMethod;

import com.mldong.auth.err.AuthErrEnum;
import com.mldong.exception.ServiceException;
import com.mldong.properties.GlobalProperties;
import com.mldong.web.LoginUserHolder;

import cn.dev33.satoken.annotation.SaIgnore;
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.fun.SaParamFunction;
import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;

/**
 * 自定义拦截器
 * @author mldong
 * @date 2023/9/20
 */
@Slf4j
public class AuthInterceptor extends SaInterceptor {
    public AuthInterceptor(SaParamFunction<Object> auth) {
        super(auth);
    }
    private static final Environment environment = SpringUtil.getBean(Environment.class);
    private static final AntPathMatcher antPathMatcher = new AntPathMatcher();
    private static final String profileActive = environment.getProperty("spring.profiles.active",String.class);
    private static final GlobalProperties globalProperties = SpringUtil.getBean(GlobalProperties.class);
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        // 忽略错误页面
        if(request.getRequestURI().equals("/error")){
            Object ex = request.getAttribute(RequestDispatcher.ERROR_EXCEPTION);
            if (ex != null) {
                // 登录态类异常逃逸到错误页：归一为未登录码（前端重新认证契约）
                Throwable cause = (Throwable) ex;
                while (cause != null && !(cause instanceof NotLoginException)) {
                    cause = cause.getCause();
                }
                if (cause != null) {
                    log.warn("登录态异常逃逸到/error，归一为未登录: uri={}", request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI));
                    ServiceException.throwBiz(AuthErrEnum.TOKEN_NOT_EXIST);
                }
                // 异常转发：保留真因，不再谎称"资源不存在"
                log.error("请求处理异常: uri={}", request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI), ex);
                ServiceException.throwBiz(99999999,"服务器内部错误");
            }
            // 真 404（无异常属性）：维持现状
            ServiceException.throwBiz(99990404,"资源不存在！");
        }
        // @SaIgnore 优先放行(在所有路径/白名单判断之前,避免被 skipPermissionCheck 逻辑绕过)
        if (handler instanceof HandlerMethod) {
            SaIgnore saIgnore = ((HandlerMethod) handler).getMethodAnnotation(SaIgnore.class);
            if (saIgnore != null) {
                return true;
            }
        }
        LoginUser loginUser = LoginUserHolder.me();
        if(loginUser!=null && loginUser.isSuperAdmin()) {
            // 超级管理员直接放行
            return true;
        }
        if(ObjectUtil.equals(profileActive,"demo")) {
            List<String> blacklist = globalProperties.getBlacklist();
            // 演示环境，无权限操作
            String uri = request.getRequestURI();
            if(CollectionUtil.isNotEmpty(blacklist) && blacklist.stream().anyMatch(s -> antPathMatcher.match(s,uri))) {
                ServiceException.throwBiz(AuthErrEnum.NO_RESOURCE_AUTH);
            }
        }
        // 开发环境跳过权限码校验:登录接口等白名单直接放行,其它接口只校验登录态,
        // 绕过 super.preHandle 内的注解 AOP(@SaCheckPermission / @SaCheckRole)
        if(globalProperties.isSkipPermissionCheck()) {
            // 白名单 URL(如 /sys/login、/sys/captcha)直接放行,不调 checkLogin
            // 与 super.preHandle 原始行为对齐:这些 URL 本来就不会触发 checkLogin
            List<String> ignoreUrlList = globalProperties.getIgnoreUrlList();
            if(CollectionUtil.isNotEmpty(ignoreUrlList) && ignoreUrlList.stream().anyMatch(s -> antPathMatcher.match(s, request.getRequestURI()))) {
                return true;
            }
            // 其它 URL:校验登录态,绕过注解 AOP,实现全局放行
            StpUtil.checkLogin();
            return true;
        }
        return super.preHandle(request, response, handler);
    }
}
