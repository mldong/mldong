package com.mldong.pwd;

import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class PwdConfigTest {

    @Test
    public void emptyObjectFallsBackToDefaults() {
        PwdConfig config = PwdConfig.parseOrNull("{}");
        assertTrue(config.isStrengthEnabled());
        assertEquals(8, config.getMinLength());
        assertEquals(3, config.getRequiredClasses());
        assertEquals(5, config.getMaxRepeat());
        assertTrue(config.isForbidUsername());
        assertEquals(90, config.getMaxAgeDays());
        assertEquals(7, config.getWarnDays());
        assertEquals(1, config.getHistoryCount());
        assertEquals(5, config.getFailLimit());
        assertEquals(30, config.getLockMinutes());
        assertTrue(config.isLoginPwdEnabled());
        assertTrue(config.getLoginPwdExemptAccounts().isEmpty());
        assertTrue(config.getLoginPwdExemptRoles().isEmpty());
    }

    @Test
    public void parseValidValues() {
        String raw = "{"
                + "\"strengthEnabled\":false,"
                + "\"minLength\":10,"
                + "\"requiredClasses\":4,"
                + "\"maxRepeat\":3,"
                + "\"forbidUsername\":false,"
                + "\"maxAgeDays\":60,"
                + "\"warnDays\":10,"
                + "\"historyCount\":2,"
                + "\"failLimit\":4,"
                + "\"lockMinutes\":15,"
                + "\"loginPwdEnabled\":false,"
                + "\"loginPwdExemptAccounts\":[\"admin\",\" ops \"],"
                + "\"loginPwdExemptRoles\":[\"dev\"]"
                + "}";
        PwdConfig config = PwdConfig.parseOrNull(raw);
        assertFalse(config.isStrengthEnabled());
        assertEquals(10, config.getMinLength());
        assertEquals(4, config.getRequiredClasses());
        assertEquals(3, config.getMaxRepeat());
        assertFalse(config.isForbidUsername());
        assertEquals(60, config.getMaxAgeDays());
        assertEquals(10, config.getWarnDays());
        assertEquals(2, config.getHistoryCount());
        assertEquals(4, config.getFailLimit());
        assertEquals(15, config.getLockMinutes());
        assertFalse(config.isLoginPwdEnabled());
        assertEquals(Arrays.asList("admin", "ops"), config.getLoginPwdExemptAccounts());
        assertEquals(Arrays.asList("dev"), config.getLoginPwdExemptRoles());
    }

    @Test
    public void invalidFieldValuesFallBackToDefaults() {
        String raw = "{"
                + "\"strengthEnabled\":\"yes\","
                + "\"minLength\":0,"
                + "\"requiredClasses\":5,"
                + "\"maxRepeat\":-1,"
                + "\"maxAgeDays\":\"abc\","
                + "\"warnDays\":1.5,"
                + "\"historyCount\":\"2\","
                + "\"failLimit\":0,"
                + "\"lockMinutes\":0,"
                + "\"loginPwdEnabled\":\"false\","
                + "\"loginPwdExemptAccounts\":\"admin\""
                + "}";
        PwdConfig config = PwdConfig.parseOrNull(raw);
        assertTrue(config.isStrengthEnabled());
        assertEquals(8, config.getMinLength());
        assertEquals(3, config.getRequiredClasses());
        assertEquals(5, config.getMaxRepeat());
        assertEquals(90, config.getMaxAgeDays());
        assertEquals(7, config.getWarnDays());
        assertEquals(2, config.getHistoryCount());
        assertEquals(0, config.getFailLimit());
        assertEquals(30, config.getLockMinutes());
        assertFalse(config.isLoginPwdEnabled());
        assertTrue(config.getLoginPwdExemptAccounts().isEmpty());
    }

    @Test
    public void invalidRawFallsBackToNull() {
        assertNull(PwdConfig.parseOrNull(null));
        assertNull(PwdConfig.parseOrNull(""));
        assertNull(PwdConfig.parseOrNull("[]"));
        assertNull(PwdConfig.parseOrNull("not-json"));
    }
}
