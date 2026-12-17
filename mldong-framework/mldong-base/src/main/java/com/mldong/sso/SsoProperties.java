package com.mldong.sso;

import cn.hutool.core.util.StrUtil;
import com.mldong.context.constant.ConstantContextHolder;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * SSO 配置读取：SSO_ENABLED / SSO_CONFIG（环境变量优先），验签密钥仅读环境变量。
 */
@Component
public class SsoProperties {
    public static final String SSO_ENABLED = "SSO_ENABLED";
    public static final String SSO_CONFIG = "SSO_CONFIG";
    public static final String SSO_VERIFY_KEY = "SSO_VERIFY_KEY";
    public static final String SSO_VERIFY_KEY_PREFIX = "SSO_VERIFY_KEY_";

    public boolean isEnabled() {
        String value = ConstantContextHolder.getSysConfig(SSO_ENABLED, String.class, false);
        return "true".equalsIgnoreCase(StrUtil.trim(value));
    }

    public SsoConfig getConfig() {
        String raw = ConstantContextHolder.getSysConfig(SSO_CONFIG, String.class, false);
        return SsoConfig.parse(raw);
    }

    /**
     * 按对端编码取密钥：SSO_VERIFY_KEY_{NORMALIZED_CODE}，缺失回落全局 SSO_VERIFY_KEY。
     */
    public String resolveVerifyKey(String peerCode) {
        if (StrUtil.isNotBlank(peerCode)) {
            String peerKey = System.getenv(SSO_VERIFY_KEY_PREFIX + normalizeCode(peerCode));
            if (StrUtil.isNotBlank(peerKey)) {
                return peerKey.trim();
            }
        }
        String globalKey = System.getenv(SSO_VERIFY_KEY);
        return StrUtil.isBlank(globalKey) ? null : globalKey.trim();
    }

    public static String normalizeCode(String code) {
        if (StrUtil.isBlank(code)) {
            return "";
        }
        StringBuilder sb = new StringBuilder(code.length());
        String upper = code.trim().toUpperCase(Locale.ROOT);
        for (int i = 0; i < upper.length(); i++) {
            char c = upper.charAt(i);
            boolean asciiAlnum = (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9');
            sb.append(asciiAlnum ? c : '_');
        }
        return sb.toString();
    }
}
