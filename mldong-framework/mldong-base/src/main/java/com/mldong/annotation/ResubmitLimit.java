package com.mldong.annotation;


import java.lang.annotation.*;
import java.util.concurrent.TimeUnit;

/**
 * 重复提交限制
 * @author mldong
 * @date 2022/6/2
 */
@Inherited
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.METHOD})
public @interface ResubmitLimit {
    String name() default "";//名称-唯一标识
    int autoReleaseTime() default 5; // 默认解锁时间 默认5s解锁
    TimeUnit timeUnit() default TimeUnit.SECONDS; // 默认解锁时间单位s
}
