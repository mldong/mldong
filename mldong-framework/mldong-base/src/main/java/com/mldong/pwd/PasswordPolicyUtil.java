package com.mldong.pwd;

import cn.hutool.core.util.StrUtil;
import com.mldong.exception.ServiceException;
import org.dromara.hutool.crypto.SecureUtil;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * 口令安全策略工具：强度校验 / 默认密码判定 / 登录口令状态计算
 */
public class PasswordPolicyUtil {
    private PasswordPolicyUtil() {
    }

    /**
     * 校验密码强度，不满足时抛出 PWD_WEAK（附明细，`；` 拼接）
     * 强度校验全员含超管，由配置中的 strengthEnabled 控制是否启用
     */
    public static void checkStrength(String password, String userName, PwdConfig config) {
        if (config == null || !config.isStrengthEnabled()) {
            return;
        }
        if (StrUtil.isEmpty(password)) {
            ServiceException.throwBiz(PwdErrEnum.PWD_WEAK.getCode(), "密码不能为空");
        }
        List<String> errors = new ArrayList<>();
        int minLength = config.getMinLength();
        if (password.length() < minLength) {
            errors.add(StrUtil.format("长度不少于{}位", minLength));
        }
        int required = config.getRequiredClasses();
        if (countClasses(password) < required) {
            errors.add(StrUtil.format("需包含大写字母、小写字母、数字、特殊符号中至少{}种", required));
        }
        int maxRepeat = config.getMaxRepeat();
        if (maxRepeat > 0) {
            int repeat = 1;
            int max = 1;
            for (int i = 1; i < password.length(); i++) {
                if (password.charAt(i) == password.charAt(i - 1)) {
                    repeat++;
                    if (repeat > max) {
                        max = repeat;
                    }
                } else {
                    repeat = 1;
                }
            }
            if (max > maxRepeat) {
                errors.add(StrUtil.format("连续重复字符不得超过{}个", maxRepeat));
            }
        }
        if (config.isForbidUsername() && StrUtil.isNotEmpty(userName)) {
            if (password.contains(userName) || userName.contains(password)) {
                errors.add("密码不能包含用户名");
            }
        }
        if (!errors.isEmpty()) {
            ServiceException.throwBiz(PwdErrEnum.PWD_WEAK.getCode(), StrUtil.join("；", errors));
        }
    }

    /**
     * 当前密码是否等于系统默认密码（实时按当前 M_DEFAULT_PASSWORD 比对）
     */
    public static boolean isDefaultPassword(String passwordHash, String salt, String defaultPassword) {
        if (StrUtil.isEmpty(passwordHash)) {
            return false;
        }
        return SecureUtil.md5(defaultPassword + salt).equals(passwordHash);
    }

    public static PwdStatus computePwdStatus(String passwordHash, String salt, boolean superAdmin,
                                             Date pwdUpdateTime, boolean pwdLogin,
                                             String defaultPassword, PwdConfig config) {
        return computePwdStatus(passwordHash, salt, superAdmin, pwdUpdateTime, pwdLogin, defaultPassword, config, new Date());
    }

    /**
     * 计算登录口令状态：超管豁免；非密码登录不置位；
     * 默认密码命中优先于有效期；maxAgeDays=0 不限；warnDays=0 不提醒。
     */
    public static PwdStatus computePwdStatus(String passwordHash, String salt, boolean superAdmin,
                                             Date pwdUpdateTime, boolean pwdLogin,
                                             String defaultPassword, PwdConfig config, Date now) {
        if (config == null || !pwdLogin || superAdmin) {
            return PwdStatus.none();
        }
        if (isDefaultPassword(passwordHash, salt, defaultPassword)) {
            return new PwdStatus(true, false, null);
        }
        int maxAgeDays = config.getMaxAgeDays();
        if (maxAgeDays > 0) {
            if (pwdUpdateTime == null) {
                return new PwdStatus(false, true, null);
            }
            long days = daysBetween(pwdUpdateTime, now);
            if (days >= maxAgeDays) {
                return new PwdStatus(false, true, null);
            }
            int warnDays = config.getWarnDays();
            if (warnDays > 0 && days >= maxAgeDays - warnDays) {
                return new PwdStatus(false, false, (int) (maxAgeDays - days));
            }
        }
        return PwdStatus.none();
    }

    private static int countClasses(String password) {
        boolean lower = false;
        boolean upper = false;
        boolean digit = false;
        boolean special = false;
        for (int i = 0; i < password.length(); i++) {
            char c = password.charAt(i);
            if (c >= 'a' && c <= 'z') {
                lower = true;
            } else if (c >= 'A' && c <= 'Z') {
                upper = true;
            } else if (c >= '0' && c <= '9') {
                digit = true;
            } else {
                special = true;
            }
        }
        int classes = 0;
        if (lower) classes++;
        if (upper) classes++;
        if (digit) classes++;
        if (special) classes++;
        return classes;
    }

    private static long daysBetween(Date from, Date to) {
        LocalDate start = Instant.ofEpochMilli(from.getTime()).atZone(ZoneId.systemDefault()).toLocalDate();
        LocalDate end = Instant.ofEpochMilli(to.getTime()).atZone(ZoneId.systemDefault()).toLocalDate();
        return Math.abs(ChronoUnit.DAYS.between(start, end));
    }
}
