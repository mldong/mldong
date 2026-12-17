package com.mldong.sso;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.util.StrUtil;
import org.dromara.hutool.json.JSONArray;
import org.dromara.hutool.json.JSONObject;
import org.dromara.hutool.json.JSONUtil;
import com.mldong.exception.ServiceException;
import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * SSO_CONFIG 配置模型
 */
@Data
public class SsoConfig implements Serializable {
    private static final long serialVersionUID = 1L;
    public static final long DEFAULT_TICKET_TTL_SECONDS = 60L;
    public static final long MAX_TICKET_TTL_SECONDS = 600L;

    private String systemCode = "";
    private long ticketTtlSeconds = DEFAULT_TICKET_TTL_SECONDS;
    private List<SsoTrustedSystem> trustedSystems = new ArrayList<>();

    public static SsoConfig defaultConfig() {
        return new SsoConfig();
    }

    public SsoTrustedSystem findTrustedSystem(String code) {
        if (StrUtil.isBlank(code) || CollectionUtil.isEmpty(trustedSystems)) {
            return null;
        }
        for (SsoTrustedSystem trustedSystem : trustedSystems) {
            if (trustedSystem != null && code.equals(trustedSystem.getCode())) {
                return trustedSystem;
            }
        }
        return null;
    }

    public static SsoConfig parse(String raw) {
        if (StrUtil.isBlank(raw)) {
            return defaultConfig();
        }
        if (!JSONUtil.isTypeJSONObject(raw)) {
            ServiceException.throwBiz(SsoErrEnum.SSO_CONFIG_INVALID);
        }
        JSONObject obj;
        try {
            obj = JSONUtil.parseObj(raw);
        } catch (Exception e) {
            ServiceException.throwBiz(SsoErrEnum.SSO_CONFIG_INVALID);
            return defaultConfig();
        }
        SsoConfig config = new SsoConfig();
        Object systemCode = obj.getObj("systemCode");
        if (systemCode != null && !(systemCode instanceof CharSequence)) {
            ServiceException.throwBiz(SsoErrEnum.SSO_CONFIG_INVALID);
        }
        config.setSystemCode(systemCode == null ? "" : StrUtil.trim(systemCode.toString()));

        Object ttl = obj.getObj("ticketTtlSeconds");
        long ttlSeconds = DEFAULT_TICKET_TTL_SECONDS;
        if (ttl != null) {
            if (!(ttl instanceof Number)) {
                ServiceException.throwBiz(SsoErrEnum.SSO_CONFIG_INVALID);
            }
            long parsed = ((Number) ttl).longValue();
            if (parsed > 0) {
                ttlSeconds = Math.min(parsed, MAX_TICKET_TTL_SECONDS);
            }
        }
        config.setTicketTtlSeconds(ttlSeconds);

        Object trusted = obj.getObj("trustedSystems");
        if (trusted != null) {
            if (!(trusted instanceof JSONArray)) {
                ServiceException.throwBiz(SsoErrEnum.SSO_CONFIG_INVALID);
            }
            JSONArray trustedArray = (JSONArray) trusted;
            for (int i = 0; i < trustedArray.size(); i++) {
                Object item = trustedArray.getObj(i);
                if (!(item instanceof JSONObject)) {
                    ServiceException.throwBiz(SsoErrEnum.SSO_CONFIG_INVALID);
                }
                config.getTrustedSystems().add(parseTrustedSystem((JSONObject) item));
            }
        }
        return config;
    }

    private static SsoTrustedSystem parseTrustedSystem(JSONObject item) {
        SsoTrustedSystem trustedSystem = new SsoTrustedSystem();
        trustedSystem.setCode(trimToEmpty(item.getObj("code")));
        trustedSystem.setEntryUrl(trimToEmpty(item.getObj("entryUrl")));
        String identityField = trimToEmpty(item.getObj("identityField"));
        trustedSystem.setIdentityField(StrUtil.isBlank(identityField) ? "userName" : identityField);
        Object autoCreate = item.getObj("autoCreate");
        if (autoCreate instanceof Boolean) {
            trustedSystem.setAutoCreate((Boolean) autoCreate);
        } else if (autoCreate instanceof CharSequence) {
            trustedSystem.setAutoCreate(!"false".equalsIgnoreCase(autoCreate.toString().trim()));
        }
        Object roleIds = item.getObj("defaultRoleIds");
        List<String> roleIdList = new ArrayList<>();
        if (roleIds instanceof JSONArray) {
            JSONArray roleArray = (JSONArray) roleIds;
            for (int i = 0; i < roleArray.size(); i++) {
                String value = trimToEmpty(roleArray.getObj(i));
                if (StrUtil.isNotEmpty(value)) {
                    roleIdList.add(value);
                }
            }
        }
        trustedSystem.setDefaultRoleIds(roleIdList);
        trustedSystem.setDefaultDeptId(trimToEmpty(item.getObj("defaultDeptId")));
        trustedSystem.setDefaultPostId(trimToEmpty(item.getObj("defaultPostId")));
        return trustedSystem;
    }

    private static String trimToEmpty(Object value) {
        return value == null ? "" : StrUtil.trim(Convert.toStr(value, ""));
    }
}
