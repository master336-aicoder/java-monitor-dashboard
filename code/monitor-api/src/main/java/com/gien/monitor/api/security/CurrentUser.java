package com.gien.monitor.api.security;

import com.gien.monitor.common.exception.BizException;
import com.gien.monitor.common.exception.ErrorCode;
import com.gien.monitor.system.auth.LoginUser;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public final class CurrentUser {

    private CurrentUser() {
    }

    public static LoginUser require() {
        LoginUser user = get();
        if (user == null) {
            throw BizException.of(ErrorCode.A0002);
        }
        return user;
    }

    public static LoginUser get() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof LoginUser user)) {
            return null;
        }
        return user;
    }

    public static String username() {
        LoginUser user = get();
        return user == null ? "system" : user.username();
    }

    public static boolean isAdmin() {
        LoginUser user = get();
        return user != null && user.isAdmin();
    }
}