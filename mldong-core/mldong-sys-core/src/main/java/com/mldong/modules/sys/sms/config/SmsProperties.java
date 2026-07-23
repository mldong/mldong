package com.mldong.modules.sys.sms.config;

import com.mldong.context.constant.ConstantContextHolder;
import lombok.Getter;
import org.springframework.stereotype.Component;

/**
 * 短信模块配置(读 sys_config)
 * <p>
 * 框架启动时 {@code ConstantsInitListener} 把 sys_config 表加载到内存,
 * 这里通过 {@code ConstantContextHolder} 取值,支持后台动态修改无需重启。
 * </p>
 *
 * @author mldong
 * @date 2026-07-22
 */
@Getter
@Component
public class SmsProperties {

    /** 短信厂商(mock/aliyun/tencent) */
    public String getSender() {
        return ConstantContextHolder.getSysConfigWithDefault("SMS_SENDER", String.class, "mock");
    }

    /** 验证码位数 */
    public Integer getCodeLength() {
        return ConstantContextHolder.getSysConfigWithDefault("SMS_CODE_LENGTH", Integer.class, 6);
    }

    /** 验证码 TTL(秒) */
    public Integer getCodeTtlSeconds() {
        return ConstantContextHolder.getSysConfigWithDefault("SMS_CODE_TTL_SECONDS", Integer.class, 300);
    }

    /** 模板缓存 TTL(秒) */
    public Long getTemplateCacheSeconds() {
        return ConstantContextHolder.getSysConfigWithDefault("SMS_TEMPLATE_CACHE_SECONDS", Long.class, 600L);
    }

    /** 同手机号 1 分钟内最多发送次数 */
    public Integer getRatelimitPhone1Min() {
        return ConstantContextHolder.getSysConfigWithDefault("SMS_RATELIMIT_PHONE_1MIN", Integer.class, 1);
    }

    /** 同手机号 1 小时内最多发送次数 */
    public Integer getRatelimitPhone1Hour() {
        return ConstantContextHolder.getSysConfigWithDefault("SMS_RATELIMIT_PHONE_1HOUR", Integer.class, 5);
    }

    /** 同手机号 1 天内最多发送次数 */
    public Integer getRatelimitPhone1Day() {
        return ConstantContextHolder.getSysConfigWithDefault("SMS_RATELIMIT_PHONE_1DAY", Integer.class, 10);
    }

    /** 同 IP 1 分钟内最多发送次数 */
    public Integer getRatelimitIp1Min() {
        return ConstantContextHolder.getSysConfigWithDefault("SMS_RATELIMIT_IP_1MIN", Integer.class, 10);
    }
}