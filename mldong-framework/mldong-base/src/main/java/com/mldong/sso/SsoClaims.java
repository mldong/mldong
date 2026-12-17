package com.mldong.sso;

import lombok.Builder;
import lombok.Data;

import java.io.Serializable;

/**
 * SSO 票据 claims
 */
@Data
@Builder
public class SsoClaims implements Serializable {
    private static final long serialVersionUID = 1L;

    private String iss;
    private String aud;
    private String sub;
    private String subType;
    private String jti;
    private long iat;
    private long exp;
    private String name;
    private String mobilePhone;
}
