package com.gien.monitor.system.auth;

import com.gien.monitor.common.exception.BizException;
import com.gien.monitor.common.exception.ErrorCode;
import com.gien.monitor.dao.entity.SysUser;
import com.gien.monitor.system.audit.AuditService;
import com.gien.monitor.system.role.SysRoleService;
import com.gien.monitor.system.user.SysUserService;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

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

    public LoginResult login(String username, String password, String ip) {
        SysUser user = userService.findByUsername(username);
        if (user == null || !userService.matches(password, user.getPassword())) {
            auditService.record(null, username, "LOGIN", "auth", null, "bad credentials", ip, "FAILED");
            throw BizException.of(ErrorCode.A5003);
        }
        if (!"ACTIVE".equalsIgnoreCase(user.getStatus())) {
            auditService.record(user.getId(), username, "LOGIN", "auth", null, "user disabled", ip, "FAILED");
            throw BizException.of(ErrorCode.A5002);
        }
        List<String> roles = userService.roleCodesOf(user.getId());
        List<String> permissions = roleService.permissionCodesOf(roles);
        LoginUser loginUser = new LoginUser(user.getId(), user.getUsername(), user.getRealName(), roles, permissions);
        String accessToken = jwtService.createAccessToken(loginUser);
        String refreshToken = jwtService.createRefreshToken(loginUser);
        tokenStore.saveRefreshToken(refreshToken, user.getId(), jwtService.refreshTtlSeconds());
        userService.markLogin(user.getId());
        auditService.record(user.getId(), username, "LOGIN", "auth", null, "login success", ip, "SUCCESS");
        return new LoginResult(accessToken, refreshToken, jwtService.accessTtlSeconds(), loginUser);
    }

    public LoginResult refresh(String refreshToken) {
        if (!tokenStore.isValidRefreshToken(refreshToken)) {
            throw BizException.of(ErrorCode.A5004, "refresh token is invalid or expired");
        }
        Claims claims;
        try {
            claims = jwtService.parse(refreshToken);
        } catch (Exception ex) {
            throw BizException.of(ErrorCode.A5004, "refresh token is invalid or expired");
        }
        if (!"refresh".equals(claims.get("type", String.class))) {
            throw BizException.of(ErrorCode.A5004, "token type mismatch");
        }
        LoginUser loginUser = jwtService.toLoginUser(claims);
        String accessToken = jwtService.createAccessToken(loginUser);
        return new LoginResult(accessToken, refreshToken, jwtService.accessTtlSeconds(), loginUser);
    }

    public void logout(String accessToken, String refreshToken) {
        if (refreshToken != null && !refreshToken.isBlank()) {
            tokenStore.revokeRefreshToken(refreshToken);
        }
        if (accessToken != null && !accessToken.isBlank()) {
            tokenStore.revokeAccessToken(accessToken, jwtService.accessTtlSeconds());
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
        if (!"access".equals(claims.get("type", String.class))) {
            throw BizException.of(ErrorCode.A0002, "token type mismatch");
        }
        return jwtService.toLoginUser(claims);
    }

    public record LoginResult(String accessToken, String refreshToken, long expiresIn, LoginUser user) {
    }
}