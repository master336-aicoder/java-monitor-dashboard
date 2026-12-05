package com.gien.monitor.system.user;

import com.gien.monitor.common.exception.BizException;
import com.gien.monitor.common.exception.ErrorCode;
import com.gien.monitor.system.config.SysConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Password and lockout policy resolved from sys_config, so operators can tune it without a redeploy.
 */
@Component
@RequiredArgsConstructor
public class PasswordPolicy {

    public static final String KEY_MIN_LENGTH = "security.password.min-length";
    public static final String KEY_COMPLEXITY = "security.password.complexity";
    public static final String KEY_EXPIRE_DAYS = "security.password.expire-days";
    public static final String KEY_MAX_FAILURES = "security.login.max-failures";
    public static final String KEY_LOCK_MINUTES = "security.login.lock-minutes";
    public static final String KEY_MAX_SESSIONS = "security.session.max-per-user";

    private final SysConfigService configService;

    public int minLength() {
        return intValue(KEY_MIN_LENGTH, 8);
    }

    public int complexity() {
        return intValue(KEY_COMPLEXITY, 3);
    }

    public int expireDays() {
        return intValue(KEY_EXPIRE_DAYS, 0);
    }

    public int maxFailures() {
        return intValue(KEY_MAX_FAILURES, 5);
    }

    public int lockMinutes() {
        return intValue(KEY_LOCK_MINUTES, 15);
    }

    public int maxSessions() {
        return intValue(KEY_MAX_SESSIONS, 5);
    }

    /**
     * Validates a raw password against the configured policy and returns a human readable violation message.
     */
    public void validate(String rawPassword) {
        if (rawPassword == null || rawPassword.isBlank()) {
            throw BizException.of(ErrorCode.A5007, "密码不能为空");
        }
        int minLength = minLength();
        if (rawPassword.length() < minLength) {
            throw BizException.of(ErrorCode.A5007, "密码长度不能少于 " + minLength + " 位");
        }
        int required = complexity();
        if (required <= 0) {
            return;
        }
        int categories = 0;
        if (rawPassword.chars().anyMatch(Character::isUpperCase)) {
            categories++;
        }
        if (rawPassword.chars().anyMatch(Character::isLowerCase)) {
            categories++;
        }
        if (rawPassword.chars().anyMatch(Character::isDigit)) {
            categories++;
        }
        if (rawPassword.chars().anyMatch(ch -> !Character.isLetterOrDigit(ch))) {
            categories++;
        }
        if (categories < required) {
            throw BizException.of(ErrorCode.A5007,
                    "密码需包含大写字母、小写字母、数字、特殊符号中的至少 " + required + " 类");
        }
    }

    /**
     * Describes the active policy for the UI hints.
     */
    public Policy describe() {
        return new Policy(minLength(), complexity(), expireDays(), maxFailures(), lockMinutes(), maxSessions());
    }

    private int intValue(String key, int defaultValue) {
        String raw = configService.get(key, String.valueOf(defaultValue));
        try {
            return Integer.parseInt(raw.trim());
        } catch (RuntimeException ex) {
            return defaultValue;
        }
    }

    public record Policy(int minLength, int complexity, int expireDays, int maxFailures, int lockMinutes,
                         int maxSessions) {

        public List<String> hints() {
            List<String> hints = new ArrayList<>();
            hints.add("长度不少于 " + minLength + " 位");
            if (complexity > 0) {
                hints.add("包含大写字母、小写字母、数字、特殊符号中的至少 " + complexity + " 类");
            }
            if (expireDays > 0) {
                hints.add("每 " + expireDays + " 天需要更换密码");
            }
            return hints;
        }
    }
}