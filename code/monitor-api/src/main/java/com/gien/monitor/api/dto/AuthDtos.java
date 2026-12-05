package com.gien.monitor.api.dto;

import java.util.List;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(String username, String password) {
    }

    public record RefreshRequest(String refreshToken) {
    }

    public record ChangePasswordRequest(String oldPassword, String newPassword) {
    }

    public record ResetPasswordRequest(String newPassword) {
    }

    public record UserSaveRequest(String username, String password, String realName, String email, String phone,
                                 String remark, String status, List<Long> roleIds) {
    }

    public record ProfileUpdateRequest(String realName, String email, String phone) {
    }

    public record RoleSaveRequest(String code, String name, String remark, List<String> permissionCodes) {
    }

    public record IdsRequest(List<Long> ids) {
    }
}