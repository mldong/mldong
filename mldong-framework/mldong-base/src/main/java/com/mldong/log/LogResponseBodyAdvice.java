package com.mldong.log;

import com.mldong.base.CommonResult;
import com.mldong.util.JsonTool;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

@ControllerAdvice
@ConditionalOnProperty(prefix = "g",name = "log.response-body-enabled",havingValue = "true")
public class LogResponseBodyAdvice implements ResponseBodyAdvice {
    @Override
    public boolean supports(MethodParameter methodParameter, Class aClass) {
        return true;
    }

    @Override
    public Object beforeBodyWrite(Object o, MethodParameter methodParameter, MediaType mediaType, Class aClass, ServerHttpRequest serverHttpRequest, ServerHttpResponse serverHttpResponse) {
        if(o!=null && o instanceof CommonResult) {
            LogParam logParam = LogHolder.get();
            if(logParam!=null) {
                logParam.setResData(JsonTool.toJson(logParam));
            }
        }
        return o;
    }
}
