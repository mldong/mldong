package com.mldong.log;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * @author mldong
 * @date 2025/12/17
 */
public class LogInterceptor implements HandlerInterceptor {
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if (handler instanceof HandlerMethod) {
            HandlerMethod handlerMethod = (HandlerMethod) handler;
            LogParam logParam = LogHolder.get();
            if (logParam != null) {
                logParam.setClassName(handlerMethod.getBeanType().getName());
                logParam.setMethodName(handlerMethod.getMethod().getName());
                // 获取方法上的 @ApiOperation 注解
                Operation apiOperation = handlerMethod.getMethodAnnotation(Operation.class);
                if (apiOperation != null && !apiOperation.summary().isEmpty()) {
                    logParam.setName(apiOperation.summary()); // 使用注解中的 value 作为名称
                } else {
                    logParam.setName(handlerMethod.getBeanType().getSimpleName()+"."+handlerMethod.getMethod().getName()); // 使用方法名作为名称
                }
            }
        }
        return true;
    }
}