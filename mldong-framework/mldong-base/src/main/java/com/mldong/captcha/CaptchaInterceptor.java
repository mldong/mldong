package com.mldong.captcha;

import com.mldong.annotation.CaptchaValid;
import com.mldong.exception.ServiceException;
import org.dromara.hutool.extra.spring.SpringUtil;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * @author mldong
 * @date 2024/2/29
 */
public class CaptchaInterceptor implements HandlerInterceptor {
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)  {
        if(handler instanceof HandlerMethod) {
            HandlerMethod handlerMethod = (HandlerMethod) handler;
            CaptchaValid captchaValid = handlerMethod.getMethodAnnotation(CaptchaValid.class);
            if(captchaValid!=null) {
                CaptchaManager captchaManager = SpringUtil.getBean(CaptchaManager.class);
                if(!captchaManager.validate(request, captchaValid)){
                    ServiceException.throwBiz(99999999, "图片验证码错误");
                }
            }
        }
        return true;
    }
}
