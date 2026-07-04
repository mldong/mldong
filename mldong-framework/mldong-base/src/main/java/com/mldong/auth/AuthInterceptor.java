package com.mldong.auth;

import cn.dev33.satoken.fun.SaParamFunction;
import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import com.mldong.auth.err.AuthErrEnum;
import com.mldong.exception.ServiceException;
import com.mldong.properties.GlobalProperties;
import com.mldong.web.LoginUserHolder;
import org.dromara.hutool.extra.spring.SpringUtil;
import org.springframework.core.env.Environment;
import org.springframework.util.AntPathMatcher;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;

/**
 * 自定义拦截器
 * @author mldong
 * @date 2023/9/20
 */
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
            ServiceException.throwBiz(99990404,"资源不存在！");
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
        // 开发环境跳过权限码校验:手动做登录校验(保留),然后绕过 super.preHandle
        // 内的 sa-token 注解 AOP(@SaCheckPermission / @SaCheckRole),实现全局放行
        if(globalProperties.isSkipPermissionCheck()) {
            StpUtil.checkLogin();
            return true;
        }
        return super.preHandle(request, response, handler);
    }
}
