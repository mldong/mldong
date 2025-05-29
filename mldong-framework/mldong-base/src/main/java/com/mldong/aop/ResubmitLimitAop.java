package com.mldong.aop;

import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.SecureUtil;
import cn.hutool.json.JSONUtil;
import com.mldong.annotation.ResubmitLimit;
import com.mldong.exception.ServiceException;
import com.mldong.util.HttpServletUtil;
import com.mldong.util.RedisUtil;
import com.mldong.web.LoginUserHolder;
import com.mldong.web.QueryParamHolder;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.annotation.Pointcut;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 *  重复提交限制
 * @author mldong
 * @date 2022/6/2
 */
@Aspect
@Order(110)
@Component
public class ResubmitLimitAop {
    /**
     * 重复提交切入点
     *
     */
    @Pointcut("@annotation(com.mldong.annotation.ResubmitLimit)")
    private void getResubmitLimitPointCut() {
    }
    /**
     * 重复提交切入点
     *
     */
    @Before(value = "getResubmitLimitPointCut() && @annotation(resubmitLimit)", argNames = "joinPoint,resubmitLimit")
    public void doResubmitLimit(JoinPoint joinPoint, ResubmitLimit resubmitLimit) {
        String signature = SecureUtil.md5(JSONUtil.toJsonStr(QueryParamHolder.me()));

        // 自动生成 name（如果未指定）
        String targetClass = joinPoint.getTarget().getClass().getName();
        String methodName = joinPoint.getSignature().getName();
        String effectiveName = StrUtil.isNotBlank(resubmitLimit.name()) ? resubmitLimit.name() : targetClass + "." + methodName;
        String userName = "";
        if(LoginUserHolder.me() == null){
            userName = SecureUtil.md5(HttpServletUtil.getClientIP()+HttpServletUtil.getClientBrowser());
        } else {
            userName = LoginUserHolder.getUserName();
        }
        String lockKey = String.format("resubmit_limit:%s:user_%s:params_%s",
                effectiveName,
                userName,
                signature);
        // 同一个接口、同一个人、相同参数，在某一时间范围内，定义为重复提交
        boolean enable = RedisUtil.lock(lockKey, StrUtil.uuid(), resubmitLimit.autoReleaseTime(), resubmitLimit.timeUnit());
        if(!enable) {
            throw new ServiceException(99999999, "不可重复提交");
        }
    }
}
