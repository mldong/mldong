package com.mldong.exception;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import com.mldong.auth.err.AuthErrEnum;
import com.mldong.base.CommonResult;
import com.mldong.base.ErrEnum;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.Set;
import java.util.stream.Collectors;

/**
 * 统一异常处理
 * @author mldong
 * @date 2023/9/20
 */
@RestControllerAdvice
@Slf4j
@ResponseStatus(HttpStatus.OK)
public class GlobalExceptionHandler {

    /**
     * MyStpLogicJwtForSimple 的 jwt 层失效码集合，逐个点名，禁止扩成区间
     */
    private static final Set<Integer> JWT_NOT_LOGIN_CODES = Set.of(30201, 30202, 30203, 30204, 30205);

    @ExceptionHandler(Exception.class)
    public CommonResult handler(Exception e) {
        log.error("异常",e);
        return CommonResult.fail(e.getMessage());
    }
    @ExceptionHandler(ServiceException.class)
    public CommonResult serviceExceptionHandler(ServiceException e) {
        // jwt层失效码(解析失败/签名无效/loginType无效/已过期/未配置秘钥)归一为未登录码，前端仅识别99990403；原始码语义保留在日志
        if(JWT_NOT_LOGIN_CODES.contains(e.getCode())) {
            log.warn("jwt层失效码{}({})归一为未登录码99990403", e.getCode(), e.getErrorMessage());
            return CommonResult.fail(AuthErrEnum.TOKEN_NOT_EXIST);
        }
        log.error("业务异常：", e);
        return CommonResult.fail(new ErrEnum() {
            @Override
            public Integer getCode() {
                return e.getCode();
            }

            @Override
            public String getMessage() {
                return e.getErrorMessage();
            }
        }, e.getData());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public CommonResult methodArgumentNotValidExceptionHandler(MethodArgumentNotValidException e) {
        log.error("参数校验异常：", e);
        // field1,errMsg1;field2,errMsg2
        String msg = e.getBindingResult().getAllErrors().stream().map(item->{
            FieldError fieldError = (FieldError) item;
            String field = fieldError.getField();
            String errMsg = fieldError.getDefaultMessage();
            return field + "," + errMsg;
        }).collect(Collectors.joining(";"));
        return CommonResult.fail(new ErrEnum() {
            @Override
            public Integer getCode() {
                return 99999999;
            }

            @Override
            public String getMessage() {
                return msg;
            }
        });
    }

    /**
     * 未映射路径。Boot 3 起 Spring MVC 在请求处理过程中直接抛该异常，不再按 404 转发 /error，
     * AuthInterceptor 的 99990404 分支因此失效；此处接管，回与 Boot 2 同码同文案，
     * 不把框架内部消息（含请求 URI）透给客户端。
     * @param e
     * @return
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public CommonResult noResourceFoundExceptionHandler(NoResourceFoundException e) {
        log.warn("未映射资源: {} {}", e.getHttpMethod(), e.getResourcePath());
        return CommonResult.fail(99990404, "资源不存在！");
    }

    /**
     * 没有权限时
     * @param e
     * @return
     */
    @ExceptionHandler(NotPermissionException.class)
    public CommonResult notPermissionExceptionHandler(NotPermissionException e) {
        return CommonResult.fail(AuthErrEnum.NO_RESOURCE_AUTH.getCode(),e.getMessage());
    }
    /**
     * token无效时
     * @param e
     * @return
     */
    @ExceptionHandler(NotLoginException.class)
    public CommonResult notLoginExceptionHandler(NotLoginException e) {
        // 码值恒为99990403(前端重新认证契约)，仅按分型输出可读msg
        return CommonResult.fail(AuthErrEnum.TOKEN_NOT_EXIST.getCode(),AuthErrEnum.TOKEN_NOT_EXIST.getMessage()+"："+notLoginTypeMessage(e));
    }

    private String notLoginTypeMessage(NotLoginException e) {
        switch (e.getType()) {
            case NotLoginException.NOT_TOKEN: return "未提供token";
            case NotLoginException.INVALID_TOKEN: return "token无效";
            case NotLoginException.TOKEN_TIMEOUT: return "token已过期";
            case NotLoginException.BE_REPLACED: return "token已被顶下线";
            case NotLoginException.KICK_OUT: return "token已被踢下线";
            case NotLoginException.TOKEN_FREEZE: return "token已被冻结";
            case NotLoginException.NO_PREFIX: return "未按照指定前缀提交token";
            default: return e.getMessage();
        }
    }
}
