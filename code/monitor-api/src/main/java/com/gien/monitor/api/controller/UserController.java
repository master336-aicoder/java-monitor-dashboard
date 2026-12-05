package com.gien.monitor.api.controller;

import com.gien.monitor.api.dto.AuthDtos;
import com.gien.monitor.api.security.CurrentUser;
import com.gien.monitor.common.api.ApiResponse;
import com.gien.monitor.common.api.PageResult;
import com.gien.monitor.common.exception.BizException;
import com.gien.monitor.common.exception.ErrorCode;
import com.gien.monitor.dao.entity.AuditLog;
import com.gien.monitor.dao.entity.SysUser;
import com.gien.monitor.dao.entity.SysUserSession;
import com.gien.monitor.domain.support.PageQuery;
import com.gien.monitor.system.audit.AuditService;
import com.gien.monitor.system.user.PasswordPolicy;
import com.gien.monitor.system.user.SysUserService;
import com.gien.monitor.system.user.UserSessionService;
import com.gien.monitor.system.user.UserSummary;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {

    private final SysUserService userService;
    private final UserSessionService sessionService;
    private final AuditService auditService;

    @GetMapping
    @PreAuthorize("hasAuthority('system:user')")
    public ApiResponse<PageResult<UserSummary>> page(PageQuery query,
                                                     @RequestParam(required = false) String status,
                                                     @RequestParam(required = false) String roleCode) {
        return ApiResponse.ok(userService.page(query, status, roleCode));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('system:user')")
    public ApiResponse<UserSummary> get(@PathVariable Long id) {
        return ApiResponse.ok(userService.detail(id));
    }

    @GetMapping("/{id}/roles")
    @PreAuthorize("hasAuthority('system:user')")
    public ApiResponse<List<Long>> roles(@PathVariable Long id) {
        return ApiResponse.ok(userService.roleIdsOf(id));
    }

    @GetMapping("/{id}/sessions")
    @PreAuthorize("hasAuthority('system:user')")
    public ApiResponse<List<SysUserSession>> sessions(@PathVariable Long id) {
        return ApiResponse.ok(sessionService.listActive(id));
    }

    @GetMapping("/{id}/login-history")
    @PreAuthorize("hasAuthority('system:user')")
    public ApiResponse<PageResult<AuditLog>> loginHistory(@PathVariable Long id, PageQuery query) {
        SysUser user = userService.get(id);
        return ApiResponse.ok(auditService.page(query, "LOGIN", user.getUsername(), null));
    }

    @GetMapping("/password-policy")
    public ApiResponse<PasswordPolicy.Policy> passwordPolicy() {
        return ApiResponse.ok(userService.passwordPolicy());
    }

    @PostMapping
    @PreAuthorize("hasAuthority('system:user')")
    public ApiResponse<UserSummary> create(@RequestBody AuthDtos.UserSaveRequest request) {
        SysUser user = new SysUser();
        user.setUsername(request.username());
        user.setPassword(request.password());
        user.setRealName(request.realName());
        user.setEmail(request.email());
        user.setPhone(request.phone());
        user.setRemark(request.remark());
        user.setStatus(request.status() == null ? SysUserService.STATUS_ACTIVE : request.status());
        SysUser created = userService.create(user, request.roleIds());
        auditService.record(CurrentUser.get() == null ? null : CurrentUser.get().userId(), CurrentUser.username(),
                "CREATE", "sys_user", String.valueOf(created.getId()), created.getUsername(), null, "SUCCESS");
        return ApiResponse.ok(userService.detail(created.getId()));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('system:user')")
    public ApiResponse<UserSummary> update(@PathVariable Long id, @RequestBody AuthDtos.UserSaveRequest request) {
        SysUser patch = new SysUser();
        patch.setRealName(request.realName());
        patch.setEmail(request.email());
        patch.setPhone(request.phone());
        patch.setRemark(request.remark());
        patch.setStatus(request.status());
        userService.update(id, patch, request.roleIds());
        auditService.record(CurrentUser.get().userId(), CurrentUser.username(),
                "UPDATE", "sys_user", String.valueOf(id), request.username(), null, "SUCCESS");
        return ApiResponse.ok(userService.detail(id));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('system:user')")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        if (id.equals(CurrentUser.get().userId())) {
            throw BizException.of(ErrorCode.A0006, "不能删除当前登录账号");
        }
        SysUser target = userService.get(id);
        userService.delete(id);
        auditService.record(CurrentUser.get().userId(), CurrentUser.username(),
                "DELETE", "sys_user", String.valueOf(id), target.getUsername(), null, "SUCCESS");
        return ApiResponse.ok();
    }

    @PostMapping("/{id}/reset-password")
    @PreAuthorize("hasAuthority('system:user')")
    public ApiResponse<Void> resetPassword(@PathVariable Long id,
                                           @RequestBody(required = false) AuthDtos.ResetPasswordRequest request) {
        userService.resetPassword(id, request == null ? null : request.newPassword());
        auditService.record(CurrentUser.get().userId(), CurrentUser.username(),
                "RESET_PASSWORD", "sys_user", String.valueOf(id), null, null, "SUCCESS");
        return ApiResponse.ok();
    }

    @PostMapping("/{id}/unlock")
    @PreAuthorize("hasAuthority('system:user')")
    public ApiResponse<Void> unlock(@PathVariable Long id) {
        userService.unlock(id);
        auditService.record(CurrentUser.get().userId(), CurrentUser.username(),
                "UNLOCK", "sys_user", String.valueOf(id), null, null, "SUCCESS");
        return ApiResponse.ok();
    }

    @PostMapping("/{id}/force-logout")
    @PreAuthorize("hasAuthority('system:user')")
    public ApiResponse<Void> forceLogout(@PathVariable Long id) {
        userService.forceLogout(id);
        auditService.record(CurrentUser.get().userId(), CurrentUser.username(),
                "FORCE_LOGOUT", "sys_user", String.valueOf(id), null, null, "SUCCESS");
        return ApiResponse.ok();
    }

    @PostMapping("/change-password")
    public ApiResponse<Void> changePassword(@RequestBody AuthDtos.ChangePasswordRequest request) {
        userService.changePassword(CurrentUser.require().userId(), request.oldPassword(), request.newPassword());
        auditService.record(CurrentUser.require().userId(), CurrentUser.username(),
                "CHANGE_PASSWORD", "sys_user", null, null, null, "SUCCESS");
        return ApiResponse.ok();
    }
}