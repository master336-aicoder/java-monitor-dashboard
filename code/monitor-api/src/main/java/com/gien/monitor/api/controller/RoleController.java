package com.gien.monitor.api.controller;

import com.gien.monitor.api.dto.AuthDtos;
import com.gien.monitor.common.api.ApiResponse;
import com.gien.monitor.dao.entity.SysPermission;
import com.gien.monitor.dao.entity.SysRole;
import com.gien.monitor.system.role.SysRoleService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.List;

@RestController
@RequestMapping("/api/v1/roles")
@RequiredArgsConstructor
public class RoleController {

    private final SysRoleService roleService;

    @PreAuthorize("hasAuthority('system:role')")
    @GetMapping
    public ApiResponse<List<SysRole>> list() {
        return ApiResponse.ok(roleService.list());
    }

    @PreAuthorize("hasAuthority('system:role')")
    @GetMapping("/{id}")
    public ApiResponse<SysRole> get(@PathVariable Long id) {
        return ApiResponse.ok(roleService.get(id));
    }

    @PreAuthorize("hasAuthority('system:role')")
    @GetMapping("/{id}/permissions")
    public ApiResponse<List<String>> permissions(@PathVariable Long id) {
        return ApiResponse.ok(roleService.permissionCodesOfRole(id));
    }

    @PreAuthorize("hasAuthority('system:role')")
    @GetMapping("/permissions")
    public ApiResponse<List<SysPermission>> allPermissions() {
        return ApiResponse.ok(roleService.listPermissions());
    }

    @PreAuthorize("hasAuthority('system:role')")
    @PostMapping
    public ApiResponse<SysRole> create(@RequestBody AuthDtos.RoleSaveRequest request) {
        SysRole role = new SysRole();
        role.setCode(request.code());
        role.setName(request.name());
        role.setRemark(request.remark());
        return ApiResponse.ok(roleService.save(role, request.permissionCodes()));
    }

    @PreAuthorize("hasAuthority('system:role')")
    @PutMapping("/{id}")
    public ApiResponse<SysRole> update(@PathVariable Long id, @RequestBody AuthDtos.RoleSaveRequest request) {
        SysRole role = new SysRole();
        role.setId(id);
        role.setCode(request.code());
        role.setName(request.name());
        role.setRemark(request.remark());
        return ApiResponse.ok(roleService.save(role, request.permissionCodes()));
    }

    @PreAuthorize("hasAuthority('system:role')")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        roleService.delete(id);
        return ApiResponse.ok();
    }
}