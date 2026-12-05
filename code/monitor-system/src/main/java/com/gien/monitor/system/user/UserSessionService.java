package com.gien.monitor.system.user;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.gien.monitor.dao.entity.SysUserSession;
import com.gien.monitor.dao.mapper.SysUserSessionMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registry of online sessions. The access token carries a {@code jti}; this service owns its lifecycle so
 * operators can list and force-logout devices without waiting for the token to expire.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserSessionService {

    private static final Duration ACTIVE_CACHE_TTL = Duration.ofSeconds(30);
    private static final Duration TOUCH_INTERVAL = Duration.ofMinutes(2);

    private final SysUserSessionMapper sessionMapper;

    private final Map<String, CachedActive> activeCache = new ConcurrentHashMap<>();
    private final Map<String, Long> lastTouch = new ConcurrentHashMap<>();

    public void create(Long userId, String username, String jti, String ip, String userAgent,
                       LocalDateTime expiresAt, int maxSessions) {
        if (jti == null) {
            return;
        }
        SysUserSession session = new SysUserSession();
        session.setUserId(userId);
        session.setUsername(username);
        session.setJti(jti);
        session.setIp(ip);
        session.setUserAgent(truncate(userAgent, 255));
        session.setLoginAt(LocalDateTime.now());
        session.setLastActiveAt(LocalDateTime.now());
        session.setExpiresAt(expiresAt);
        session.setRevoked(0);
        sessionMapper.insert(session);
        activeCache.put(jti, new CachedActive(true, System.currentTimeMillis()));
        if (maxSessions > 0) {
            enforceLimit(userId, maxSessions);
        }
    }

    /**
     * Returns false when the session was revoked or never existed, which invalidates the access token.
     */
    public boolean isActive(String jti) {
        if (jti == null) {
            return true;
        }
        CachedActive cached = activeCache.get(jti);
        long now = System.currentTimeMillis();
        if (cached != null && now - cached.checkedAt() < ACTIVE_CACHE_TTL.toMillis()) {
            return cached.active();
        }
        SysUserSession session = sessionMapper.selectOne(new LambdaQueryWrapper<SysUserSession>()
                .eq(SysUserSession::getJti, jti).last("limit 1"));
        boolean active = session != null
                && (session.getRevoked() == null || session.getRevoked() == 0)
                && session.getExpiresAt() != null
                && session.getExpiresAt().isAfter(LocalDateTime.now());
        activeCache.put(jti, new CachedActive(active, now));
        return active;
    }

    public void touch(String jti) {
        if (jti == null) {
            return;
        }
        long now = System.currentTimeMillis();
        Long previous = lastTouch.put(jti, now);
        if (previous != null && now - previous < TOUCH_INTERVAL.toMillis()) {
            return;
        }
        try {
            sessionMapper.update(null, new LambdaUpdateWrapper<SysUserSession>()
                    .eq(SysUserSession::getJti, jti)
                    .set(SysUserSession::getLastActiveAt, LocalDateTime.now()));
        } catch (RuntimeException ex) {
            log.debug("touch session failed: {}", ex.getMessage());
        }
    }

    public List<SysUserSession> listActive(Long userId) {
        return sessionMapper.selectList(new LambdaQueryWrapper<SysUserSession>()
                .eq(SysUserSession::getUserId, userId)
                .eq(SysUserSession::getRevoked, 0)
                .gt(SysUserSession::getExpiresAt, LocalDateTime.now())
                .orderByDesc(SysUserSession::getLoginAt));
    }

    public List<SysUserSession> listByUser(Long userId) {
        return sessionMapper.selectList(new LambdaQueryWrapper<SysUserSession>()
                .eq(SysUserSession::getUserId, userId)
                .orderByDesc(SysUserSession::getLoginAt)
                .last("limit 50"));
    }

    public void revoke(String jti) {
        if (jti == null) {
            return;
        }
        sessionMapper.update(null, new LambdaUpdateWrapper<SysUserSession>()
                .eq(SysUserSession::getJti, jti)
                .set(SysUserSession::getRevoked, 1));
        activeCache.put(jti, new CachedActive(false, System.currentTimeMillis()));
        lastTouch.remove(jti);
    }

    public int revokeAll(Long userId) {
        int updated = sessionMapper.update(null, new LambdaUpdateWrapper<SysUserSession>()
                .eq(SysUserSession::getUserId, userId)
                .eq(SysUserSession::getRevoked, 0)
                .set(SysUserSession::getRevoked, 1));
        activeCache.clear();
        lastTouch.clear();
        return updated;
    }

    public int purgeExpired() {
        return sessionMapper.delete(new LambdaQueryWrapper<SysUserSession>()
                .lt(SysUserSession::getExpiresAt, LocalDateTime.now().minusDays(1)));
    }

    private void enforceLimit(Long userId, int maxSessions) {
        List<SysUserSession> active = listActive(userId);
        if (active.size() <= maxSessions) {
            return;
        }
        active.stream()
                .skip(maxSessions)
                .forEach(session -> revoke(session.getJti()));
    }

    private String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }

    private record CachedActive(boolean active, long checkedAt) {
    }
}