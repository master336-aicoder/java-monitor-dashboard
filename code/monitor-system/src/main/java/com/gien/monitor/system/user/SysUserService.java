package com.gien.monitor.system.user;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gien.monitor.common.api.PageResult;
import com.gien.monitor.common.exception.BizException;
import com.gien.monitor.common.exception.ErrorCode;
import com.gien.monitor.dao.entity.SysRole;
import com.gien.monitor.dao.entity.SysUser;
import com.gien.monitor.dao.entity.SysUserRole;
import com.gien.monitor.dao.mapper.SysRoleMapper;
import com.gien.monitor.dao.mapper.SysUserMapper;
import com.gien.monitor.dao.mapper.SysUserRoleMapper;
import com.gien.monitor.domain.support.PageQuery;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SysUserService {

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public PageResult<SysUser> page(PageQuery query, String status) {
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getDeleted, 0)
                .eq(StringUtils.hasText(status), SysUser::getStatus, status)
                .and(StringUtils.hasText(query.getKeyword()), w -> w
                        .like(SysUser::getUsername, query.getKeyword())
                        .or().like(SysUser::getRealName, query.getKeyword()))
                .orderByAsc(SysUser::getId);
        Page<SysUser> page = userMapper.selectPage(new Page<>(query.safePage(), query.safeSize()), wrapper);
        page.getRecords().forEach(user -> user.setPassword(null));
        return PageResult.of(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize());
    }

    public SysUser findByUsername(String username) {
        return userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, username).eq(SysUser::getDeleted, 0).last("limit 1"));
    }

    public SysUser get(Long id) {
        SysUser user = userMapper.selectById(id);
        if (user == null || (user.getDeleted() != null && user.getDeleted() == 1)) {
            throw BizException.of(ErrorCode.A5001);
        }
        user.setPassword(null);
        return user;
    }

    public List<String> roleCodesOf(Long userId) {
        List<SysUserRole> links = userRoleMapper.selectList(
                new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getUserId, userId));
        List<String> codes = new ArrayList<>();
        for (SysUserRole link : links) {
            SysRole role = roleMapper.selectById(link.getRoleId());
            if (role != null) {
                codes.add(role.getCode());
            }
        }
        return codes;
    }

    public List<Long> roleIdsOf(Long userId) {
        List<SysUserRole> links = userRoleMapper.selectList(
                new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getUserId, userId));
        return links.stream().map(SysUserRole::getRoleId).toList();
    }

    @Transactional
    public SysUser create(SysUser user, List<Long> roleIds) {
        if (findByUsername(user.getUsername()) != null) {
            throw BizException.of(ErrorCode.A0006, "username already exists");
        }
        user.setId(null);
        user.setDeleted(0);
        user.setCreatedAt(LocalDateTime.now());
        user.setUpdatedAt(LocalDateTime.now());
        if (user.getStatus() == null) {
            user.setStatus("ACTIVE");
        }
        String raw = user.getPassword() == null || user.getPassword().isBlank() ? "Monitor@123" : user.getPassword();
        user.setPassword(passwordEncoder.encode(raw));
        userMapper.insert(user);
        bindRoles(user.getId(), roleIds);
        return get(user.getId());
    }

    @Transactional
    public SysUser update(Long id, SysUser patch, List<Long> roleIds) {
        SysUser existing = userMapper.selectById(id);
        if (existing == null) {
            throw BizException.of(ErrorCode.A5001);
        }
        patch.setId(id);
        patch.setPassword(null);
        patch.setCreatedAt(null);
        patch.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(patch);
        if (roleIds != null) {
            userRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getUserId, id));
            bindRoles(id, roleIds);
        }
        return get(id);
    }

    @Transactional
    public void delete(Long id) {
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw BizException.of(ErrorCode.A5001);
        }
        user.setDeleted(1);
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
    }

    @Transactional
    public void resetPassword(Long id, String newPassword) {
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw BizException.of(ErrorCode.A5001);
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
    }

    public void changePassword(Long id, String oldPassword, String newPassword) {
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw BizException.of(ErrorCode.A5001);
        }
        if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
            throw BizException.of(ErrorCode.A5003, "old password is incorrect");
        }
        resetPassword(id, newPassword);
    }

    public boolean matches(String rawPassword, String encoded) {
        return encoded != null && passwordEncoder.matches(rawPassword, encoded);
    }

    public void markLogin(Long id) {
        SysUser user = userMapper.selectById(id);
        if (user != null) {
            user.setLastLoginAt(LocalDateTime.now());
            userMapper.updateById(user);
        }
    }

    private void bindRoles(Long userId, List<Long> roleIds) {
        if (roleIds == null) {
            return;
        }
        for (Long roleId : roleIds) {
            SysUserRole link = new SysUserRole();
            link.setUserId(userId);
            link.setRoleId(roleId);
            userRoleMapper.insert(link);
        }
    }
}