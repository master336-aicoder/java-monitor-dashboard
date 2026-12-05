package com.gien.monitor.system.user;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gien.monitor.common.api.PageResult;
import com.gien.monitor.common.exception.BizException;
import com.gien.monitor.common.exception.ErrorCode;
import com.gien.monitor.dao.entity.SysRole;
import com.gien.monitor.dao.entity.SysUser;
import com.gien.monitor.dao.entity.SysUserRole;
import com.gien.monitor.dao.entity.SysUserSession;
import com.gien.monitor.dao.mapper.SysRoleMapper;
import com.gien.monitor.dao.mapper.SysUserMapper;
import com.gien.monitor.dao.mapper.SysUserRoleMapper;
import com.gien.monitor.domain.support.PageQuery;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class SysUserService {

    public static final String DEFAULT_PASSWORD = "Monitor@123";
    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_DISABLED = "DISABLED";
    public static final String STATUS_LOCKED = "LOCKED";
    public static final String ROLE_ADMIN = "ADMIN";

    private static final long TOKEN_VERSION_CACHE_MS = 15_000L;

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final PasswordPolicy passwordPolicy;
    private final UserSessionService sessionService;
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    private final Map<Long, CachedVersion> versionCache = new ConcurrentHashMap<>();

    public PageResult<UserSummary> page(PageQuery query, String status, String roleCode) {
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getDeleted, 0)
                .and(StringUtils.hasText(query.getKeyword()), w -> w
                        .like(SysUser::getUsername, query.getKeyword())
                        .or().like(SysUser::getRealName, query.getKeyword())
                        .or().like(SysUser::getEmail, query.getKeyword()));
        if (STATUS_LOCKED.equalsIgnoreCase(status)) {
            wrapper.gt(SysUser::getLockedUntil, LocalDateTime.now());
        } else if (STATUS_DISABLED.equalsIgnoreCase(status)) {
            wrapper.eq(SysUser::getStatus, STATUS_DISABLED);
        } else if (STATUS_ACTIVE.equalsIgnoreCase(status)) {
            wrapper.eq(SysUser::getStatus, STATUS_ACTIVE)
                    .and(w -> w.isNull(SysUser::getLockedUntil).or().le(SysUser::getLockedUntil, LocalDateTime.now()));
        }
        if (StringUtils.hasText(roleCode)) {
            List<Long> userIds = userIdsOfRole(roleCode);
            if (userIds.isEmpty()) {
                return PageResult.of(List.of(), 0L, query.safePage(), query.safeSize());
            }
            wrapper.in(SysUser::getId, userIds);
        }
        wrapper.orderByAsc(SysUser::getId);
        Page<SysUser> page = userMapper.selectPage(new Page<>(query.safePage(), query.safeSize()), wrapper);
        Map<Long, List<String>> roleCodes = roleCodesByUser(page.getRecords().stream().map(SysUser::getId).toList());
        Map<Long, List<String>> roleNames = roleNamesByUser(page.getRecords().stream().map(SysUser::getId).toList());
        List<UserSummary> records = page.getRecords().stream()
                .map(user -> UserSummary.of(user, roleCodes.get(user.getId()), roleNames.get(user.getId())))
                .toList();
        return PageResult.of(records, page.getTotal(), page.getCurrent(), page.getSize());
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

    public UserSummary detail(Long id) {
        SysUser user = get(id);
        return UserSummary.of(user, roleCodesOf(id), roleNamesOf(id));
    }

    public List<String> roleCodesOf(Long userId) {
        List<String> codes = new ArrayList<>();
        for (Long roleId : roleIdsOf(userId)) {
            SysRole role = roleMapper.selectById(roleId);
            if (role != null) {
                codes.add(role.getCode());
            }
        }
        return codes;
    }

    public List<String> roleNamesOf(Long userId) {
        List<String> names = new ArrayList<>();
        for (Long roleId : roleIdsOf(userId)) {
            SysRole role = roleMapper.selectById(roleId);
            if (role != null) {
                names.add(role.getName());
            }
        }
        return names;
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
        boolean defaultPassword = user.getPassword() == null || user.getPassword().isBlank();
        String raw = defaultPassword ? DEFAULT_PASSWORD : user.getPassword();
        passwordPolicy.validate(raw);
        user.setId(null);
        user.setDeleted(0);
        user.setCreatedAt(LocalDateTime.now());
        user.setUpdatedAt(LocalDateTime.now());
        user.setTokenVersion(0);
        user.setFailedAttempts(0);
        user.setPwdUpdatedAt(LocalDateTime.now());
        user.setMustChangePassword(defaultPassword ? 1 : 0);
        if (user.getStatus() == null) {
            user.setStatus(STATUS_ACTIVE);
        }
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
        boolean disabling = patch.getStatus() != null && STATUS_DISABLED.equals(patch.getStatus())
                && !STATUS_DISABLED.equals(existing.getStatus());
        patch.setId(id);
        patch.setUsername(null);
        patch.setPassword(null);
        patch.setCreatedAt(null);
        patch.setUpdatedAt(LocalDateTime.now());
        patch.setTokenVersion(null);
        patch.setFailedAttempts(null);
        patch.setLockedUntil(null);
        patch.setMustChangePassword(null);
        patch.setPwdUpdatedAt(null);
        patch.setLastLoginAt(null);
        patch.setLastLoginIp(null);
        patch.setDeleted(null);
        userMapper.updateById(patch);
        if (roleIds != null) {
            userRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getUserId, id));
            bindRoles(id, roleIds);
        }
        if (disabling) {
            forceLogout(id);
        }
        return get(id);
    }

    @Transactional
    public void delete(Long id) {
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw BizException.of(ErrorCode.A5001);
        }
        // The administrator group must never be emptied: refuse to remove the last active ADMIN.
        if (roleCodesOf(id).contains(ROLE_ADMIN) && countActiveAdmins() <= 1) {
            throw BizException.of(ErrorCode.A0006, "不能删除最后一个系统管理员账号");
        }
        // Soft delete keeps the audit trail, so the username is released for reuse by suffixing it.
        String name = user.getUsername() == null ? "" : user.getUsername();
        if (name.length() > 40) {
            name = name.substring(0, 40);
        }
        user.setUsername(name + "#deleted#" + id);
        user.setStatus(STATUS_DISABLED);
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
        // The logic-delete column is managed by MyBatis-Plus, so updateById cannot flip it.
        userMapper.deleteById(id);
        forceLogout(id);
    }

    private long countActiveAdmins() {
        List<SysUserRole> links = userRoleMapper.selectList(new LambdaQueryWrapper<SysUserRole>()
                .eq(SysUserRole::getRoleId, roleIdOf(ROLE_ADMIN)));
        long active = 0;
        for (SysUserRole link : links) {
            SysUser user = userMapper.selectById(link.getUserId());
            if (user != null && !Integer.valueOf(1).equals(user.getDeleted())
                    && STATUS_ACTIVE.equals(user.getStatus())) {
                active++;
            }
        }
        return active;
    }

    private Long roleIdOf(String roleCode) {
        SysRole role = roleMapper.selectOne(new LambdaQueryWrapper<SysRole>()
                .eq(SysRole::getCode, roleCode).last("limit 1"));
        return role == null ? -1L : role.getId();
    }

    @Transactional
    public void resetPassword(Long id, String newPassword) {
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw BizException.of(ErrorCode.A5001);
        }
        String raw = newPassword == null || newPassword.isBlank() ? DEFAULT_PASSWORD : newPassword;
        passwordPolicy.validate(raw);
        user.setPassword(passwordEncoder.encode(raw));
        user.setPwdUpdatedAt(LocalDateTime.now());
        user.setMustChangePassword(1);
        user.setFailedAttempts(0);
        user.setLockedUntil(null);
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
        forceLogout(id);
    }

    public void changePassword(Long id, String oldPassword, String newPassword) {
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw BizException.of(ErrorCode.A5001);
        }
        if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
            throw BizException.of(ErrorCode.A5003, "原密码不正确");
        }
        if (newPassword != null && passwordEncoder.matches(newPassword, user.getPassword())) {
            throw BizException.of(ErrorCode.A5007, "新密码不能与原密码相同");
        }
        passwordPolicy.validate(newPassword);
        user.setPassword(passwordEncoder.encode(newPassword));
        user.setPwdUpdatedAt(LocalDateTime.now());
        user.setMustChangePassword(0);
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
        // keep the current session, drop the rest
        List<SysUserSession> sessions = sessionService.listActive(id);
        sessions.forEach(session -> sessionService.revoke(session.getJti()));
    }

    @Transactional
    public void unlock(Long id) {
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw BizException.of(ErrorCode.A5001);
        }
        user.setLockedUntil(null);
        user.setFailedAttempts(0);
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
    }

    public boolean matches(String rawPassword, String encoded) {
        return encoded != null && passwordEncoder.matches(rawPassword, encoded);
    }

    public void markLogin(Long id, String ip) {
        userMapper.update(null, new LambdaUpdateWrapper<SysUser>()
                .eq(SysUser::getId, id)
                .set(SysUser::getLastLoginAt, LocalDateTime.now())
                .set(SysUser::getLastLoginIp, ip)
                .set(SysUser::getFailedAttempts, 0)
                .set(SysUser::getLockedUntil, null));
    }

    /**
     * Counts a failed login and locks the account once the configured threshold is reached.
     *
     * @return the number of remaining attempts before the account is locked, or 0 when just locked
     */
    @Transactional
    public int recordLoginFailure(SysUser user) {
        int maxFailures = passwordPolicy.maxFailures();
        int attempts = (user.getFailedAttempts() == null ? 0 : user.getFailedAttempts()) + 1;
        LambdaUpdateWrapper<SysUser> update = new LambdaUpdateWrapper<SysUser>()
                .eq(SysUser::getId, user.getId())
                .set(SysUser::getFailedAttempts, attempts);
        if (maxFailures > 0 && attempts >= maxFailures) {
            update.set(SysUser::getLockedUntil, LocalDateTime.now().plusMinutes(passwordPolicy.lockMinutes()))
                    .set(SysUser::getFailedAttempts, 0);
            userMapper.update(null, update);
            log.warn("account {} locked after {} consecutive failures", user.getUsername(), attempts);
            return 0;
        }
        userMapper.update(null, update);
        return maxFailures > 0 ? Math.max(0, maxFailures - attempts) : -1;
    }

    public boolean isLocked(SysUser user) {
        return user.getLockedUntil() != null && user.getLockedUntil().isAfter(LocalDateTime.now());
    }

    /**
     * Invalidates every token issued for the user by bumping the token version and revoking sessions.
     */
    public void forceLogout(Long id) {
        userMapper.update(null, new LambdaUpdateWrapper<SysUser>()
                .eq(SysUser::getId, id)
                .setSql("token_version = token_version + 1"));
        versionCache.remove(id);
        sessionService.revokeAll(id);
    }

    public int tokenVersion(Long userId) {
        CachedVersion cached = versionCache.get(userId);
        long now = System.currentTimeMillis();
        if (cached != null && now - cached.checkedAt() < TOKEN_VERSION_CACHE_MS) {
            return cached.version();
        }
        SysUser user = userMapper.selectById(userId);
        int version = user == null || user.getTokenVersion() == null ? 0 : user.getTokenVersion();
        versionCache.put(userId, new CachedVersion(version, now));
        return version;
    }

    public PasswordPolicy.Policy passwordPolicy() {
        return passwordPolicy.describe();
    }

    /**
     * True when the password must be rotated because of the configured expiry window.
     */
    public boolean passwordExpired(SysUser user) {
        int days = passwordPolicy.expireDays();
        if (days <= 0 || user.getPwdUpdatedAt() == null) {
            return false;
        }
        return user.getPwdUpdatedAt().plusDays(days).isBefore(LocalDateTime.now());
    }

    public UserSummary updateProfile(Long userId, String realName, String email, String phone) {
        SysUser patch = new SysUser();
        patch.setId(userId);
        patch.setRealName(realName);
        patch.setEmail(email);
        patch.setPhone(phone);
        patch.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(patch);
        return detail(userId);
    }

    private List<Long> userIdsOfRole(String roleCode) {
        SysRole role = roleMapper.selectOne(new LambdaQueryWrapper<SysRole>()
                .eq(SysRole::getCode, roleCode).last("limit 1"));
        if (role == null) {
            return List.of();
        }
        return userRoleMapper.selectList(new LambdaQueryWrapper<SysUserRole>()
                        .eq(SysUserRole::getRoleId, role.getId()))
                .stream().map(SysUserRole::getUserId).toList();
    }

    private Map<Long, List<String>> roleCodesByUser(List<Long> userIds) {
        Map<Long, List<String>> result = new HashMap<>();
        if (userIds == null || userIds.isEmpty()) {
            return result;
        }
        List<SysUserRole> links = userRoleMapper.selectList(
                new LambdaQueryWrapper<SysUserRole>().in(SysUserRole::getUserId, userIds));
        Map<Long, SysRole> roles = new HashMap<>();
        for (SysRole role : roleMapper.selectList(null)) {
            roles.put(role.getId(), role);
        }
        for (SysUserRole link : links) {
            SysRole role = roles.get(link.getRoleId());
            if (role != null) {
                result.computeIfAbsent(link.getUserId(), key -> new ArrayList<>()).add(role.getCode());
            }
        }
        return result;
    }

    private Map<Long, List<String>> roleNamesByUser(List<Long> userIds) {
        Map<Long, List<String>> result = new HashMap<>();
        if (userIds == null || userIds.isEmpty()) {
            return result;
        }
        List<SysUserRole> links = userRoleMapper.selectList(
                new LambdaQueryWrapper<SysUserRole>().in(SysUserRole::getUserId, userIds));
        Map<Long, SysRole> roles = new HashMap<>();
        for (SysRole role : roleMapper.selectList(null)) {
            roles.put(role.getId(), role);
        }
        for (SysUserRole link : links) {
            SysRole role = roles.get(link.getRoleId());
            if (role != null) {
                result.computeIfAbsent(link.getUserId(), key -> new ArrayList<>()).add(role.getName());
            }
        }
        return result;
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

    private record CachedVersion(int version, long checkedAt) {
    }
}