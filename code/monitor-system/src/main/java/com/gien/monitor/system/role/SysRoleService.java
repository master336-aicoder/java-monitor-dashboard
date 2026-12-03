package com.gien.monitor.system.role;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.gien.monitor.common.exception.BizException;
import com.gien.monitor.common.exception.ErrorCode;
import com.gien.monitor.dao.entity.SysPermission;
import com.gien.monitor.dao.entity.SysRole;
import com.gien.monitor.dao.entity.SysRolePermission;
import com.gien.monitor.dao.mapper.SysPermissionMapper;
import com.gien.monitor.dao.mapper.SysRoleMapper;
import com.gien.monitor.dao.mapper.SysRolePermissionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class SysRoleService {

    private final SysRoleMapper roleMapper;
    private final SysPermissionMapper permissionMapper;
    private final SysRolePermissionMapper rolePermissionMapper;

    public List<SysRole> list() {
        return roleMapper.selectList(new LambdaQueryWrapper<SysRole>().orderByAsc(SysRole::getId));
    }

    public SysRole get(Long id) {
        SysRole role = roleMapper.selectById(id);
        if (role == null) {
            throw BizException.of(ErrorCode.A0004, "role not found");
        }
        return role;
    }

    public List<String> permissionCodesOf(List<String> roleCodes) {
        if (roleCodes == null || roleCodes.isEmpty()) {
            return List.of();
        }
        if (roleCodes.contains("ADMIN")) {
            return List.of("*");
        }
        Set<String> codes = new LinkedHashSet<>();
        for (String code : roleCodes) {
            SysRole role = roleMapper.selectOne(new LambdaQueryWrapper<SysRole>()
                    .eq(SysRole::getCode, code).last("limit 1"));
            if (role == null) {
                continue;
            }
            List<SysRolePermission> links = rolePermissionMapper.selectList(
                    new LambdaQueryWrapper<SysRolePermission>().eq(SysRolePermission::getRoleId, role.getId()));
            for (SysRolePermission link : links) {
                codes.add(link.getPermissionCode());
            }
        }
        return new ArrayList<>(codes);
    }

    public List<String> permissionCodesOfRole(Long roleId) {
        return rolePermissionMapper.selectList(
                        new LambdaQueryWrapper<SysRolePermission>().eq(SysRolePermission::getRoleId, roleId))
                .stream().map(SysRolePermission::getPermissionCode).toList();
    }

    public List<SysPermission> listPermissions() {
        return permissionMapper.selectList(new LambdaQueryWrapper<SysPermission>()
                .orderByAsc(SysPermission::getSortNo));
    }

    @Transactional
    public SysRole save(SysRole role, List<String> permissionCodes) {
        if (role.getId() == null) {
            role.setCreatedAt(LocalDateTime.now());
            roleMapper.insert(role);
        } else {
            roleMapper.updateById(role);
        }
        if (permissionCodes != null) {
            rolePermissionMapper.delete(new LambdaQueryWrapper<SysRolePermission>()
                    .eq(SysRolePermission::getRoleId, role.getId()));
            for (String code : permissionCodes) {
                SysRolePermission link = new SysRolePermission();
                link.setRoleId(role.getId());
                link.setPermissionCode(code);
                rolePermissionMapper.insert(link);
            }
        }
        return role;
    }

    @Transactional
    public void delete(Long id) {
        roleMapper.deleteById(id);
        rolePermissionMapper.delete(new LambdaQueryWrapper<SysRolePermission>()
                .eq(SysRolePermission::getRoleId, id));
    }
}