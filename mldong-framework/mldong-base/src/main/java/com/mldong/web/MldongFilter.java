package com.mldong.web;


import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.lang.Dict;
import cn.hutool.json.JSONUtil;
import com.mldong.auth.LoginUser;
import com.mldong.consts.CommonConstant;

import javax.servlet.*;
import javax.servlet.http.HttpServletRequest;
import java.io.IOException;

/**
 * @author mldong
 * @date 2023/9/20
 */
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
            Object object = StpUtil.getSessionByLoginId(StpUtil.getLoginId()).get(CommonConstant.LOGIN_USER_KEY);
            if(object instanceof LoginUser){
                LoginUserHolder.set((LoginUser) object);
            } else {
                LoginUser loginUser = BeanUtil.toBean(StpUtil.getExtra(CommonConstant.LOGIN_USER_KEY),LoginUser.class);
                LoginUserHolder.set(loginUser);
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
}
