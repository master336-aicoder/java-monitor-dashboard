package com.gien.monitor.api.controller;

import com.gien.monitor.api.dto.AuthDtos;
import com.gien.monitor.api.security.CurrentUser;
import com.gien.monitor.common.api.ApiResponse;
import com.gien.monitor.common.api.PageResult;
import com.gien.monitor.dao.entity.SysUser;
import com.gien.monitor.domain.support.PageQuery;
import com.gien.monitor.system.audit.AuditService;
import com.gien.monitor.system.user.SysUserService;
import lombok.RequiredArgsConstructor;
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
    private final AuditService auditService;

    @GetMapping
    public ApiResponse<PageResult<SysUser>> page(PageQuery query,
                                                 @RequestParam(required = false) String status) {
        return ApiResponse.ok(userService.page(query, status));
    }

    @GetMapping("/{id}")
    public ApiResponse<SysUser> get(@PathVariable Long id) {
        return ApiResponse.ok(userService.get(id));
    }

    @GetMapping("/{id}/roles")
    public ApiResponse<List<Long>> roles(@PathVariable Long id) {
        return ApiResponse.ok(userService.roleIdsOf(id));
    }

    @PostMapping
    public ApiResponse<SysUser> create(@RequestBody AuthDtos.UserSaveRequest request) {
        SysUser user = new SysUser();
        user.setUsername(request.username());
        user.setPassword(request.password());
        user.setRealName(request.realName());
        user.setEmail(request.email());
        user.setPhone(request.phone());
        user.setStatus(request.status() == null ? "ACTIVE" : request.status());
        SysUser created = userService.create(user, request.roleIds());
        auditService.record(CurrentUser.get() == null ? null : CurrentUser.get().userId(), CurrentUser.username(),
                "CREATE", "sys_user", String.valueOf(created.getId()), created.getUsername(), null, "SUCCESS");
        return ApiResponse.ok(created);
    }

    @PutMapping("/{id}")
    public ApiResponse<SysUser> update(@PathVariable Long id, @RequestBody AuthDtos.UserSaveRequest request) {
        SysUser patch = new SysUser();
        patch.setRealName(request.realName());
        patch.setEmail(request.email());
        patch.setPhone(request.phone());
        patch.setStatus(request.status());
        SysUser updated = userService.update(id, patch, request.roleIds());
        auditService.record(CurrentUser.get().userId(), CurrentUser.username(),
                "UPDATE", "sys_user", String.valueOf(id), updated.getUsername(), null, "SUCCESS");
        return ApiResponse.ok(updated);
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        userService.delete(id);
        auditService.record(CurrentUser.get().userId(), CurrentUser.username(),
                "DELETE", "sys_user", String.valueOf(id), null, null, "SUCCESS");
        return ApiResponse.ok();
    }

    @PostMapping("/{id}/reset-password")
    public ApiResponse<Void> resetPassword(@PathVariable Long id,
                                           @RequestBody(required = false) AuthDtos.ResetPasswordRequest request) {
        userService.resetPassword(id, request == null ? null : request.newPassword());
        auditService.record(CurrentUser.get().userId(), CurrentUser.username(),
                "RESET_PASSWORD", "sys_user", String.valueOf(id), null, null, "SUCCESS");
        return ApiResponse.ok();
    }

    @PostMapping("/change-password")
    public ApiResponse<Void> changePassword(@RequestBody AuthDtos.ChangePasswordRequest request) {
        userService.changePassword(CurrentUser.require().userId(), request.oldPassword(), request.newPassword());
        return ApiResponse.ok();
    }
}