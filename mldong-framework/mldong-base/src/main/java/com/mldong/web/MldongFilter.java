package com.mldong.web;


import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.StrUtil;
import com.mldong.auth.LoginUser;
import com.mldong.consts.CommonConstant;
import com.mldong.util.JsonTool;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import org.dromara.hutool.json.JSONUtil;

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
            QueryParamHolder.set(JsonTool.fromJson(body,Dict.class));
        } else {
            QueryParamHolder.set(Dict.create());
        }
        if(StpUtil.isLogin()) {
            Object object = StpUtil.getSessionByLoginId(StpUtil.getLoginId()).get(CommonConstant.LOGIN_USER_KEY);
            if(object instanceof LoginUser){
                LoginUserHolder.set((LoginUser) object);
            } else {
                LoginUser loginUser = JsonTool.fromJson(StrUtil.toString(StpUtil.getExtra(CommonConstant.LOGIN_USER_KEY)),LoginUser.class);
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
