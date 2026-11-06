package com.mldong.web;


import cn.dev33.satoken.jwt.exception.SaJwtException;
import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.lang.Dict;
import cn.hutool.json.JSONUtil;
import com.mldong.auth.LoginUser;
import com.mldong.auth.err.AuthErrEnum;
import com.mldong.base.CommonResult;
import com.mldong.consts.CommonConstant;
import lombok.extern.slf4j.Slf4j;

import javax.servlet.*;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * @author mldong
 * @date 2023/9/20
 */
@Slf4j
public class MldongFilter implements Filter {
    @Override
    public void doFilter(ServletRequest servletRequest, ServletResponse servletResponse, FilterChain filterChain) throws IOException, ServletException {
        MldongRequestWrapper mldongRequestWrapper = new MldongRequestWrapper((HttpServletRequest) servletRequest);
        String body = mldongRequestWrapper.getBody();
        if(JSONUtil.isTypeJSONObject(body)) {
            QueryParamHolder.set(JSONUtil.toBean(body, Dict.class));
        } else {
            QueryParamHolder.set(Dict.create());
        }
        if(StpUtil.isLogin()) {
            Object object = StpUtil.getTokenSession().get(CommonConstant.LOGIN_USER_KEY);
            if(object instanceof LoginUser){
                LoginUserHolder.set((LoginUser) object);
            } else {
                // checkLogin不验签，空用户放行只会让控制器NPE出99999999；jwt层失效必须直接按未登录应答(99990403)让前端重新认证
                try {
                    Object extra = StpUtil.getExtra(CommonConstant.LOGIN_USER_KEY);
                    if(extra == null) {
                        log.warn("token有效但jwt载荷与token-session均无用户信息，按未登录处理");
                        writeNotLogin(servletResponse);
                        return;
                    }
                    LoginUserHolder.set(BeanUtil.toBean(extra, LoginUser.class));
                } catch (SaJwtException e) {
                    log.warn("token jwt层校验失败，按未登录处理：{}", e.getMessage(), e);
                    writeNotLogin(servletResponse);
                    return;
                }
            }
        }
        try{
            filterChain.doFilter(mldongRequestWrapper, servletResponse);
        } catch (Exception e){
            throw e;
        } finally {
            LoginUserHolder.remove();
        }
    }

    private void writeNotLogin(ServletResponse servletResponse) {
        HttpServletResponse response = (HttpServletResponse) servletResponse;
        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType("application/json;charset=UTF-8");
        try {
            response.getWriter().write(JSONUtil.toJsonStr(CommonResult.fail(AuthErrEnum.TOKEN_NOT_EXIST)));
            response.getWriter().flush();
        } catch (IOException e) {
            log.warn("写未登录响应失败", e);
        }
    }
}
