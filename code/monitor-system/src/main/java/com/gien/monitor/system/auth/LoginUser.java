package com.gien.monitor.system.auth;

import java.util.List;

public record LoginUser(Long userId, String username, String realName, List<String> roles, List<String> permissions) {

    public boolean isAdmin() {
        return roles != null && roles.contains("ADMIN");
    }
}