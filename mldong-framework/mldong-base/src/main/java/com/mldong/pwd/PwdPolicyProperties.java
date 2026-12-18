package com.mldong.pwd;

import cn.hutool.core.util.StrUtil;
import com.mldong.context.constant.ConstantContextHolder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 口令安全配置读取：PWD_ENABLED / PWD_CONFIG（环境变量优先）。
 * 总开关非 true 或配置缺失/非法时按未启用处理，不阻断登录。
 */
@Slf4j
@Component
public class PwdPolicyProperties {
    public static final String PWD_ENABLED = "PWD_ENABLED";
    public static final String PWD_CONFIG = "PWD_CONFIG";

    public boolean isEnabled() {
        String value = ConstantContextHolder.getSysConfig(PWD_ENABLED, String.class, false);
        return "true".equalsIgnoreCase(StrUtil.trim(value));
    }

    /**
     * 返回生效配置；未开启或配置非法/缺失返回 null（全量旁路）
     */
    public PwdConfig getActiveConfig() {
        if (!isEnabled()) {
            return null;
        }
        String raw = ConstantContextHolder.getSysConfig(PWD_CONFIG, String.class, false);
        if (StrUtil.isBlank(raw)) {
            log.warn(">>> 口令安全已开启但 {} 缺失，按未启用处理", PWD_CONFIG);
            return null;
        }
        PwdConfig config = PwdConfig.parseOrNull(raw);
        if (config == null) {
            log.warn(">>> 口令安全配置 {} 非法（需为 JSON 对象），按未启用处理", PWD_CONFIG);
            return null;
        }
        return config;
    }
}
