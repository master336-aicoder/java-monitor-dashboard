package com.gien.monitor.system.user;

import com.gien.monitor.dao.entity.SysUser;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Read model for the user list: never carries the password hash and adds role display names.
 */
public record UserSummary(Long id, String username, String realName, String email, String phone, String remark,
                          String status, boolean locked, LocalDateTime lockedUntil, Integer failedAttempts,
                          boolean mustChangePassword, LocalDateTime lastLoginAt, String lastLoginIp,
                          LocalDateTime pwdUpdatedAt, LocalDateTime createdAt,
                          List<String> roleCodes, List<String> roleNames) {

    public static UserSummary of(SysUser user, List<String> roleCodes, List<String> roleNames) {
        boolean locked = user.getLockedUntil() != null && user.getLockedUntil().isAfter(LocalDateTime.now());
        return new UserSummary(user.getId(), user.getUsername(), user.getRealName(), user.getEmail(),
                user.getPhone(), user.getRemark(), user.getStatus(), locked, user.getLockedUntil(),
                user.getFailedAttempts(), user.getMustChangePassword() != null && user.getMustChangePassword() == 1,
                user.getLastLoginAt(), user.getLastLoginIp(), user.getPwdUpdatedAt(), user.getCreatedAt(),
                roleCodes == null ? List.of() : roleCodes, roleNames == null ? List.of() : roleNames);
    }
}