package com.mldong.pwd;

import cn.hutool.core.util.StrUtil;
import lombok.Data;
import org.dromara.hutool.json.JSONArray;
import org.dromara.hutool.json.JSONObject;
import org.dromara.hutool.json.JSONUtil;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 口令安全配置模型（PWD_CONFIG JSON）
 */
@Data
public class PwdConfig implements Serializable {
    private static final long serialVersionUID = 1L;

    private boolean strengthEnabled = true;
    private int minLength = 8;
    private int requiredClasses = 3;
    private int maxRepeat = 5;
    private boolean forbidUsername = true;
    private int maxAgeDays = 90;
    private int warnDays = 7;
    private int historyCount = 1;
    private int failLimit = 5;
    private int lockMinutes = 30;
    private boolean loginPwdEnabled = true;
    private List<String> loginPwdExemptAccounts = new ArrayList<>();
    private List<String> loginPwdExemptRoles = new ArrayList<>();

    public static PwdConfig defaultConfig() {
        return new PwdConfig();
    }

    /**
     * 解析配置；空串、非法 JSON、非对象均返回 null（调用方按未启用处理）
     */
    public static PwdConfig parseOrNull(String raw) {
        if (StrUtil.isBlank(raw) || !JSONUtil.isTypeJSONObject(raw)) {
            return null;
        }
        try {
            return parse(JSONUtil.parseObj(raw));
        } catch (Exception e) {
            return null;
        }
    }

    public static PwdConfig parse(JSONObject obj) {
        PwdConfig config = new PwdConfig();
        config.setStrengthEnabled(bool(obj, "strengthEnabled", config.strengthEnabled));
        config.setMinLength(integer(obj, "minLength", config.minLength, 1, 128));
        config.setRequiredClasses(integer(obj, "requiredClasses", config.requiredClasses, 0, 4));
        config.setMaxRepeat(integer(obj, "maxRepeat", config.maxRepeat, 0, -1));
        config.setForbidUsername(bool(obj, "forbidUsername", config.forbidUsername));
        config.setMaxAgeDays(integer(obj, "maxAgeDays", config.maxAgeDays, 0, -1));
        config.setWarnDays(integer(obj, "warnDays", config.warnDays, 0, -1));
        config.setHistoryCount(integer(obj, "historyCount", config.historyCount, 0, -1));
        config.setFailLimit(integer(obj, "failLimit", config.failLimit, 0, -1));
        config.setLockMinutes(integer(obj, "lockMinutes", config.lockMinutes, 1, -1));
        config.setLoginPwdEnabled(bool(obj, "loginPwdEnabled", config.loginPwdEnabled));
        config.setLoginPwdExemptAccounts(stringList(obj, "loginPwdExemptAccounts"));
        config.setLoginPwdExemptRoles(stringList(obj, "loginPwdExemptRoles"));
        return config;
    }

    private static boolean bool(JSONObject obj, String key, boolean def) {
        Object value = obj.getObj(key);
        if (value == null) {
            return def;
        }
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        if (value instanceof CharSequence) {
            String text = value.toString().trim();
            if ("true".equalsIgnoreCase(text)) {
                return true;
            }
            if ("false".equalsIgnoreCase(text)) {
                return false;
            }
        }
        return def;
    }

    private static int integer(JSONObject obj, String key, int def, int min, int max) {
        Object value = obj.getObj(key);
        if (value == null) {
            return def;
        }
        long parsed;
        if (value instanceof Number) {
            Number number = (Number) value;
            double d = number.doubleValue();
            if (d != Math.floor(d)) {
                return def;
            }
            parsed = number.longValue();
        } else if (value instanceof CharSequence) {
            try {
                parsed = Long.parseLong(value.toString().trim());
            } catch (Exception e) {
                return def;
            }
        } else {
            return def;
        }
        if (parsed < min || (max >= 0 && parsed > max)) {
            return def;
        }
        return (int) parsed;
    }

    private static List<String> stringList(JSONObject obj, String key) {
        List<String> result = new ArrayList<>();
        Object value = obj.getObj(key);
        if (value instanceof JSONArray) {
            JSONArray array = (JSONArray) value;
            for (int i = 0; i < array.size(); i++) {
                Object item = array.getObj(i);
                if (item instanceof CharSequence) {
                    String text = item.toString().trim();
                    if (StrUtil.isNotEmpty(text)) {
                        result.add(text);
                    }
                }
            }
        }
        return result;
    }
}
