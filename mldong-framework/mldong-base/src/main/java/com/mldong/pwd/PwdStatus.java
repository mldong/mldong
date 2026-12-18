package com.mldong.pwd;

/**
 * 登录时计算出的口令状态（默认密码待改 / 已过期 / 即将过期提醒）
 */
public class PwdStatus {
    private final boolean mustChangePwd;
    private final boolean pwdExpired;
    private final Integer warnExpire;

    public PwdStatus(boolean mustChangePwd, boolean pwdExpired, Integer warnExpire) {
        this.mustChangePwd = mustChangePwd;
        this.pwdExpired = pwdExpired;
        this.warnExpire = warnExpire;
    }

    public static PwdStatus none() {
        return new PwdStatus(false, false, null);
    }

    public boolean isMustChangePwd() {
        return mustChangePwd;
    }

    public boolean isPwdExpired() {
        return pwdExpired;
    }

    public Integer getWarnExpire() {
        return warnExpire;
    }
}
