package com.gien.monitor.api.controller;

import com.gien.monitor.api.dto.AuthDtos;
import com.gien.monitor.api.security.CurrentUser;
import com.gien.monitor.common.api.ApiResponse;
import com.gien.monitor.common.api.PageResult;
import com.gien.monitor.common.exception.BizException;
import com.gien.monitor.common.exception.ErrorCode;
import com.gien.monitor.dao.entity.AuditLog;
import com.gien.monitor.dao.entity.SysUserSession;
import com.gien.monitor.domain.support.PageQuery;
import com.gien.monitor.system.audit.AuditService;
import com.gien.monitor.system.auth.AuthService;
import com.gien.monitor.system.user.PasswordPolicy;
import com.gien.monitor.system.user.SysUserService;
import com.gien.monitor.system.user.UserSessionService;
import com.gien.monitor.system.user.UserSummary;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Personal center: every endpoint here acts on the caller only, so no permission code is required.
 */
@RestController
@RequestMapping("/api/v1/profile")
@RequiredArgsConstructor
public class ProfileController {

    private final SysUserService userService;
    private final UserSessionService sessionService;
    private final AuditService auditService;
    private final AuthService authService;

    @GetMapping
    public ApiResponse<UserSummary> profile() {
        return ApiResponse.ok(userService.detail(CurrentUser.require().userId()));
    }

    @PutMapping
    public ApiResponse<UserSummary> update(@RequestBody AuthDtos.ProfileUpdateRequest request) {
        Long userId = CurrentUser.require().userId();
        auditService.record(userId, CurrentUser.username(), "UPDATE", "profile", String.valueOf(userId),
                "update own profile", null, "SUCCESS");
        return ApiResponse.ok(userService.updateProfile(userId, request.realName(), request.email(),
                request.phone()));
    }

    @PostMapping("/password")
    public ApiResponse<Void> changePassword(@RequestBody AuthDtos.ChangePasswordRequest request,
                                            HttpServletRequest servletRequest) {
        Long userId = CurrentUser.require().userId();
        userService.changePassword(userId, request.oldPassword(), request.newPassword());
        auditService.record(userId, CurrentUser.username(), "CHANGE_PASSWORD", "profile",
                String.valueOf(userId), null, AuthController.clientIp(servletRequest), "SUCCESS");
        return ApiResponse.ok();
    }

    @GetMapping("/password-policy")
    public ApiResponse<PasswordPolicy.Policy> passwordPolicy() {
        return ApiResponse.ok(userService.passwordPolicy());
    }

    @GetMapping("/sessions")
    public ApiResponse<List<Map<String, Object>>> sessions(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        Long userId = CurrentUser.require().userId();
        String currentJti = jtiOf(authorization);
        List<Map<String, Object>> result = sessionService.listActive(userId).stream()
                .map(session -> Map.<String, Object>of(
                        "jti", session.getJti() == null ? "" : session.getJti(),
                        "ip", session.getIp() == null ? "" : session.getIp(),
                        "userAgent", session.getUserAgent() == null ? "" : session.getUserAgent(),
                        "loginAt", session.getLoginAt(),
                        "lastActiveAt", session.getLastActiveAt(),
                        "expiresAt", session.getExpiresAt(),
                        "current", session.getJti() != null && session.getJti().equals(currentJti)))
                .toList();
        return ApiResponse.ok(result);
    }

    @DeleteMapping("/sessions/{jti}")
    public ApiResponse<Void> revokeSession(@PathVariable String jti) {
        Long userId = CurrentUser.require().userId();
        SysUserSession session = sessionService.listActive(userId).stream()
                .filter(item -> jti.equals(item.getJti()))
                .findFirst()
                .orElseThrow(() -> BizException.of(ErrorCode.A0004, "会话不存在或已失效"));
        sessionService.revoke(session.getJti());
        auditService.record(userId, CurrentUser.username(), "REVOKE_SESSION", "profile", jti, null, null,
                "SUCCESS");
        return ApiResponse.ok();
    }

    @PostMapping("/sessions/revoke-others")
    public ApiResponse<Void> revokeOthers(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        Long userId = CurrentUser.require().userId();
        String currentJti = jtiOf(authorization);
        sessionService.listActive(userId).stream()
                .filter(session -> !session.getJti().equals(currentJti))
                .forEach(session -> sessionService.revoke(session.getJti()));
        auditService.record(userId, CurrentUser.username(), "REVOKE_SESSION", "profile", "others", null, null,
                "SUCCESS");
        return ApiResponse.ok();
    }

    @GetMapping("/login-history")
    public ApiResponse<PageResult<AuditLog>> loginHistory(PageQuery query) {
        return ApiResponse.ok(auditService.page(query, "LOGIN", CurrentUser.username(), null));
    }

    private String jtiOf(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            return null;
        }
        try {
            return authService.jtiOf(authorization.substring(7).trim());
        } catch (RuntimeException ex) {
            return null;
        }
    }
}