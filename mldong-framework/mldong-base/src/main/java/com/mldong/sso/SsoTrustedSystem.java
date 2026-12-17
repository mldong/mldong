package com.mldong.sso;

import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * SSO 可信对端配置
 */
@Data
public class SsoTrustedSystem implements Serializable {
    private static final long serialVersionUID = 1L;

    private String code;
    private String entryUrl;
    private String identityField = "userName";
    private boolean autoCreate = true;
    private List<String> defaultRoleIds = new ArrayList<>();
    private String defaultDeptId;
    private String defaultPostId;

    public boolean isMobilePhoneIdentity() {
        return "mobilePhone".equals(getNormalizedIdentityField());
    }

    public String getNormalizedIdentityField() {
        return "mobilePhone".equals(identityField) ? "mobilePhone" : "userName";
    }
}
