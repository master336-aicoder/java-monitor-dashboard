package com.gien.monitor.system.auth;

import com.gien.monitor.common.exception.BizException;
import com.gien.monitor.common.exception.ErrorCode;
import com.gien.monitor.dao.entity.SysUser;
import com.gien.monitor.system.audit.AuditService;
import com.gien.monitor.system.role.SysRoleService;
import com.gien.monitor.system.user.PasswordPolicy;
import com.gien.monitor.system.user.SysUserService;
import com.gien.monitor.system.user.UserSessionService;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final SysUserService userService;
    private final SysRoleService roleService;
    private final JwtService jwtService;
    private final TokenStore tokenStore;
    private final AuditService auditService;
    private final UserSessionService sessionService;
    private final PasswordPolicy passwordPolicy;

    public LoginResult login(String username, String password, String ip, String userAgent) {
        SysUser user = userService.findByUsername(username);
        if (user == null) {
            auditService.record(null, username, "LOGIN", "auth", null, "user not found", ip, "FAILED");
            throw BizException.of(ErrorCode.A5003);
        }
        if (userService.isLocked(user)) {
            auditService.record(user.getId(), username, "LOGIN", "auth", null, "account locked", ip, "FAILED");
            throw BizException.of(ErrorCode.A5006,
                    "账号已锁定，请于 " + user.getLockedUntil() + " 后重试或联系管理员解锁");
        }
        if (!userService.matches(password, user.getPassword())) {
            int remaining = userService.recordLoginFailure(user);
            auditService.record(user.getId(), username, "LOGIN", "auth", null,
                    remaining == 0 ? "bad credentials, account locked" : "bad credentials, remaining " + remaining,
                    ip, "FAILED");
            if (remaining == 0) {
                throw BizException.of(ErrorCode.A5006,
                        "密码错误次数过多，账号已锁定 " + passwordPolicy.lockMinutes() + " 分钟");
            }
            throw BizException.of(ErrorCode.A5003);
        }
        if (!SysUserService.STATUS_ACTIVE.equalsIgnoreCase(user.getStatus())) {
            auditService.record(user.getId(), username, "LOGIN", "auth", null, "user disabled", ip, "FAILED");
            throw BizException.of(ErrorCode.A5002);
        }
        boolean mustChangePassword = (user.getMustChangePassword() != null && user.getMustChangePassword() == 1)
                || userService.passwordExpired(user);
        LoginResult result = issue(user, ip, userAgent, mustChangePassword);
        userService.markLogin(user.getId(), ip);
        auditService.record(user.getId(), username, "LOGIN", "auth", null, "login success", ip, "SUCCESS");
        return result;
    }

    public LoginResult refresh(String refreshToken, String ip, String userAgent) {
        if (!tokenStore.isValidRefreshToken(refreshToken)) {
            throw BizException.of(ErrorCode.A5004, "refresh token is invalid or expired");
        }
        Claims claims;
        try {
            claims = jwtService.parse(refreshToken);
        } catch (Exception ex) {
            throw BizException.of(ErrorCode.A5004, "refresh token is invalid or expired");
        }
        if (!"refresh".equals(jwtService.type(claims))) {
            throw BizException.of(ErrorCode.A5004, "token type mismatch");
        }
        Long userId = Long.valueOf(claims.getSubject());
        SysUser user = userService.get(userId);
        if (!SysUserService.STATUS_ACTIVE.equalsIgnoreCase(user.getStatus())) {
            throw BizException.of(ErrorCode.A5002);
        }
        if (jwtService.tokenVersion(claims) != userService.tokenVersion(userId)) {
            throw BizException.of(ErrorCode.A5004, "token has been invalidated");
        }
        LoginUser loginUser = loginUserOf(user);
        String accessToken = jwtService.createAccessToken(loginUser, jwtService.newJti(),
                userService.tokenVersion(userId));
        sessionService.create(userId, user.getUsername(), jwtService.jti(jwtService.parse(accessToken)), ip,
                userAgent, LocalDateTime.now().plusSeconds(jwtService.accessTtlSeconds()),
                passwordPolicy.maxSessions());
        return new LoginResult(accessToken, refreshToken, jwtService.accessTtlSeconds(), loginUser,
                user.getMustChangePassword() != null && user.getMustChangePassword() == 1);
    }

    public void logout(String accessToken, String refreshToken) {
        if (refreshToken != null && !refreshToken.isBlank()) {
            tokenStore.revokeRefreshToken(refreshToken);
        }
        if (accessToken != null && !accessToken.isBlank()) {
            tokenStore.revokeAccessToken(accessToken, jwtService.accessTtlSeconds());
            try {
                sessionService.revoke(jwtService.jti(jwtService.parse(accessToken)));
            } catch (Exception ex) {
                log.debug("logout: cannot resolve session for token: {}", ex.getMessage());
            }
        }
    }

    public LoginUser authenticate(String accessToken) {
        if (tokenStore.isRevoked(accessToken)) {
            throw BizException.of(ErrorCode.A0002, "token has been revoked");
        }
        Claims claims;
        try {
            claims = jwtService.parse(accessToken);
        } catch (Exception ex) {
            throw BizException.of(ErrorCode.A5004, "token is invalid or expired");
        }
        if (!"access".equals(jwtService.type(claims))) {
            throw BizException.of(ErrorCode.A0002, "token type mismatch");
        }
        Long userId = Long.valueOf(claims.getSubject());
        if (jwtService.tokenVersion(claims) != userService.tokenVersion(userId)) {
            throw BizException.of(ErrorCode.A0002, "token has been invalidated, please sign in again");
        }
        String jti = jwtService.jti(claims);
        if (!sessionService.isActive(jti)) {
            throw BizException.of(ErrorCode.A0002, "session has been terminated");
        }
        sessionService.touch(jti);
        return jwtService.toLoginUser(claims);
    }

    /**
     * Returns the session id carried by an access token, or null when the token cannot be parsed.
     */
    public String jtiOf(String accessToken) {
        try {
            return jwtService.jti(jwtService.parse(accessToken));
        } catch (RuntimeException ex) {
            return null;
        }
    }

    /**
     * Rebuilds the principal from the database so permission changes take effect without re-login.
     */
    public LoginUser loginUserOf(SysUser user) {
        List<String> roles = userService.roleCodesOf(user.getId());
        List<String> permissions = expand(roleService.permissionCodesOf(roles));
        return new LoginUser(user.getId(), user.getUsername(), user.getRealName(), roles, permissions);
    }

    /**
     * The ADMIN role is stored as the wildcard {@code *}; method security needs the concrete codes, so the
     * wildcard is expanded once at token creation time.
     */
    private List<String> expand(List<String> permissions) {
        if (permissions == null || !permissions.contains("*")) {
            return permissions == null ? List.of() : permissions;
        }
        List<String> all = roleService.listPermissions().stream()
                .map(permission -> permission.getCode())
                .toList();
        return all.isEmpty() ? List.of("*") : all;
    }

    private LoginResult issue(SysUser user, String ip, String userAgent, boolean mustChangePassword) {
        LoginUser loginUser = loginUserOf(user);
        int tokenVersion = userService.tokenVersion(user.getId());
        String jti = jwtService.newJti();
        String accessToken = jwtService.createAccessToken(loginUser, jti, tokenVersion);
        String refreshToken = jwtService.createRefreshToken(loginUser, tokenVersion);
        tokenStore.saveRefreshToken(refreshToken, user.getId(), jwtService.refreshTtlSeconds());
        sessionService.create(user.getId(), user.getUsername(), jti, ip, userAgent,
                LocalDateTime.now().plusSeconds(jwtService.accessTtlSeconds()), passwordPolicy.maxSessions());
        return new LoginResult(accessToken, refreshToken, jwtService.accessTtlSeconds(), loginUser,
                mustChangePassword);
    }

    static LocalDateTime toLocal(java.util.Date date) {
        return date == null ? null : LocalDateTime.ofInstant(date.toInstant(), ZoneId.systemDefault());
    }

    public record LoginResult(String accessToken, String refreshToken, long expiresIn, LoginUser user,
                              boolean mustChangePassword) {
    }
}