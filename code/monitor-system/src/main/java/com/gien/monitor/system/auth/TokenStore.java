package com.gien.monitor.system.auth;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Stores refresh tokens and revoked access tokens. Redis is preferred; a local map keeps the
 * platform functional when Redis is not deployed.
 */
@Slf4j
@Service
public class TokenStore {

    private static final String REFRESH_PREFIX = "monitor:token:refresh:";
    private static final String REVOKED_PREFIX = "monitor:token:revoked:";

    private final StringRedisTemplate redisTemplate;
    private final Map<String, Long> localRefresh = new ConcurrentHashMap<>();
    private final Map<String, Long> localRevoked = new ConcurrentHashMap<>();
    private volatile boolean redisAvailable = true;

    public TokenStore(ObjectProvider<StringRedisTemplate> provider) {
        this.redisTemplate = provider.getIfAvailable();
    }

    public void saveRefreshToken(String token, Long userId, long ttlSeconds) {
        localRefresh.put(token, System.currentTimeMillis() + ttlSeconds * 1000);
        if (redisTemplate == null || !redisAvailable) {
            return;
        }
        try {
            redisTemplate.opsForValue().set(REFRESH_PREFIX + token, String.valueOf(userId),
                    Duration.ofSeconds(ttlSeconds));
        } catch (Exception ex) {
            redisAvailable = false;
            log.warn("redis unavailable for token store: {}", ex.getMessage());
        }
    }

    public boolean isValidRefreshToken(String token) {
        if (redisTemplate != null && redisAvailable) {
            try {
                String value = redisTemplate.opsForValue().get(REFRESH_PREFIX + token);
                if (value != null) {
                    return true;
                }
            } catch (Exception ex) {
                redisAvailable = false;
            }
        }
        Long expireAt = localRefresh.get(token);
        if (expireAt == null) {
            return false;
        }
        if (expireAt < System.currentTimeMillis()) {
            localRefresh.remove(token);
            return false;
        }
        return true;
    }

    public void revokeRefreshToken(String token) {
        localRefresh.remove(token);
        if (redisTemplate != null && redisAvailable) {
            try {
                redisTemplate.delete(REFRESH_PREFIX + token);
            } catch (Exception ex) {
                redisAvailable = false;
            }
        }
    }

    public void revokeAccessToken(String token, long ttlSeconds) {
        localRevoked.put(token, System.currentTimeMillis() + ttlSeconds * 1000);
        if (redisTemplate == null || !redisAvailable) {
            return;
        }
        try {
            redisTemplate.opsForValue().set(REVOKED_PREFIX + token, "1", Duration.ofSeconds(ttlSeconds));
        } catch (Exception ex) {
            redisAvailable = false;
        }
    }

    public boolean isRevoked(String token) {
        if (redisTemplate != null && redisAvailable) {
            try {
                if (Boolean.TRUE.equals(redisTemplate.hasKey(REVOKED_PREFIX + token))) {
                    return true;
                }
            } catch (Exception ex) {
                redisAvailable = false;
            }
        }
        Long expireAt = localRevoked.get(token);
        return expireAt != null && expireAt > System.currentTimeMillis();
    }
}