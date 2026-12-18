package com.mldong.pwd;

import com.mldong.exception.ServiceException;
import org.dromara.hutool.crypto.SecureUtil;
import org.junit.Test;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class PasswordPolicyUtilTest {

    private static ServiceException expectWeak(String password, String userName, PwdConfig config) {
        try {
            PasswordPolicyUtil.checkStrength(password, userName, config);
            fail("弱密码必须被拒绝: " + password);
            return null;
        } catch (ServiceException e) {
            return e;
        }
    }

    private static Date daysAgo(int days) {
        return Date.from(LocalDate.now().minusDays(days).atStartOfDay(ZoneId.systemDefault()).toInstant());
    }

    @Test
    public void strongPasswordPasses() {
        PasswordPolicyUtil.checkStrength("Abc12345", "mldong", PwdConfig.defaultConfig());
    }

    @Test
    public void weakDetailsAreJoinedWithSemicolon() {
        PwdConfig config = PwdConfig.defaultConfig();
        ServiceException ex = expectWeak("aaaaaa", "mldong", config);
        assertEquals(Integer.valueOf(10041025), ex.getCode());
        String message = ex.getErrorMessage();
        assertTrue(message.contains("长度不少于8位"));
        assertTrue(message.contains("至少3种"));
        assertTrue(message.contains("连续重复字符不得超过5个"));
        assertTrue(message.contains("；"));
    }

    @Test
    public void strengthSwitchOffSkipsAllChecks() {
        PwdConfig config = PwdConfig.defaultConfig();
        config.setStrengthEnabled(false);
        PasswordPolicyUtil.checkStrength("a", "a", config);
    }

    @Test
    public void repeatBoundaryAndZeroDisablesRepeatCheck() {
        PwdConfig config = PwdConfig.defaultConfig();
        PasswordPolicyUtil.checkStrength("Xaaaaa1!", "mldong", config);
        PwdConfig noRepeat = PwdConfig.defaultConfig();
        noRepeat.setMaxRepeat(0);
        PasswordPolicyUtil.checkStrength("Aaaaaaaaaa1!", "mldong", noRepeat);
    }

    @Test
    public void forbidUsernameCoversBothDirections() {
        PwdConfig config = PwdConfig.defaultConfig();
        ServiceException containsName = expectWeak("Xmldong123!", "mldong", config);
        assertTrue(containsName.getErrorMessage().contains("密码不能包含用户名"));
        ServiceException nameContainsPassword = expectWeak("Mldong@2024", "Mldong@2024x", config);
        assertTrue(nameContainsPassword.getErrorMessage().contains("密码不能包含用户名"));
    }

    @Test
    public void defaultPasswordDetection() {
        String salt = "tyszoxth";
        String hash = SecureUtil.md5("123456" + salt);
        assertTrue(PasswordPolicyUtil.isDefaultPassword(hash, salt, "123456"));
        assertFalse(PasswordPolicyUtil.isDefaultPassword(hash, salt, "654321"));
    }

    @Test
    public void computeStatusDefaultPasswordAndExemptions() {
        String salt = "s1";
        String defaultHash = SecureUtil.md5("123456" + salt);
        PwdConfig config = PwdConfig.defaultConfig();
        Date now = new Date();

        PwdStatus status = PasswordPolicyUtil.computePwdStatus(defaultHash, salt, false, daysAgo(1), true, "123456", config, now);
        assertTrue(status.isMustChangePwd());
        assertFalse(status.isPwdExpired());
        assertNull(status.getWarnExpire());

        PwdStatus superAdmin = PasswordPolicyUtil.computePwdStatus(defaultHash, salt, true, daysAgo(1), true, "123456", config, now);
        assertFalse(superAdmin.isMustChangePwd());
        assertFalse(superAdmin.isPwdExpired());

        PwdStatus granter = PasswordPolicyUtil.computePwdStatus(defaultHash, salt, false, daysAgo(1), false, "123456", config, now);
        assertFalse(granter.isMustChangePwd());
        assertFalse(granter.isPwdExpired());
    }

    @Test
    public void computeStatusExpiryAndWarnBoundary() {
        String salt = "s2";
        String strongHash = SecureUtil.md5("Abc12345" + salt);
        PwdConfig config = PwdConfig.defaultConfig();
        Date now = new Date();

        PwdStatus neverChanged = PasswordPolicyUtil.computePwdStatus(strongHash, salt, false, null, true, "123456", config, now);
        assertTrue(neverChanged.isPwdExpired());

        PwdStatus expired = PasswordPolicyUtil.computePwdStatus(strongHash, salt, false, daysAgo(90), true, "123456", config, now);
        assertTrue(expired.isPwdExpired());

        PwdStatus warn = PasswordPolicyUtil.computePwdStatus(strongHash, salt, false, daysAgo(85), true, "123456", config, now);
        assertFalse(warn.isPwdExpired());
        assertEquals(Integer.valueOf(5), warn.getWarnExpire());

        PwdStatus fresh = PasswordPolicyUtil.computePwdStatus(strongHash, salt, false, daysAgo(10), true, "123456", config, now);
        assertFalse(fresh.isPwdExpired());
        assertNull(fresh.getWarnExpire());
    }

    @Test
    public void zeroMaxAgeOrWarnDaysDisablesChecks() {
        String salt = "s3";
        String strongHash = SecureUtil.md5("Abc12345" + salt);
        Date now = new Date();

        PwdConfig noLimit = PwdConfig.defaultConfig();
        noLimit.setMaxAgeDays(0);
        PwdStatus unlimited = PasswordPolicyUtil.computePwdStatus(strongHash, salt, false, null, true, "123456", noLimit, now);
        assertFalse(unlimited.isPwdExpired());
        assertNull(unlimited.getWarnExpire());

        PwdConfig noWarn = PwdConfig.defaultConfig();
        noWarn.setWarnDays(0);
        PwdStatus quiet = PasswordPolicyUtil.computePwdStatus(strongHash, salt, false, daysAgo(88), true, "123456", noWarn, now);
        assertFalse(quiet.isPwdExpired());
        assertNull(quiet.getWarnExpire());
    }
}
