package com.gien.monitor.api.controller;

import com.gien.monitor.api.dto.AuthDtos;
import com.gien.monitor.api.security.CurrentUser;
import com.gien.monitor.common.api.ApiResponse;
import com.gien.monitor.system.auth.AuthService;
import com.gien.monitor.system.auth.LoginUser;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public ApiResponse<AuthService.LoginResult> login(@RequestBody AuthDtos.LoginRequest request,
                                                      HttpServletRequest servletRequest) {
        return ApiResponse.ok(authService.login(request.username(), request.password(),
                clientIp(servletRequest), servletRequest.getHeader("User-Agent")));
    }

    @PostMapping("/refresh")
    public ApiResponse<AuthService.LoginResult> refresh(@RequestBody AuthDtos.RefreshRequest request,
                                                        HttpServletRequest servletRequest) {
        return ApiResponse.ok(authService.refresh(request.refreshToken(), clientIp(servletRequest),
                servletRequest.getHeader("User-Agent")));
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(@RequestHeader(value = "Authorization", required = false) String authorization,
                                    @RequestBody(required = false) AuthDtos.RefreshRequest request) {
        String accessToken = authorization != null && authorization.startsWith("Bearer ")
                ? authorization.substring(7).trim() : null;
        authService.logout(accessToken, request == null ? null : request.refreshToken());
        return ApiResponse.ok();
    }

    @GetMapping("/me")
    public ApiResponse<LoginUser> me() {
        return ApiResponse.ok(CurrentUser.require());
    }

    static String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}