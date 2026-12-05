package com.gien.monitor.metric.latest;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Keeps the newest value of every series. Redis is used when available; otherwise an in-process map
 * is used so the platform still works in a single-node deployment without Redis.
 */
@Slf4j
@Service
public class LatestValueService {

    private static final String KEY_PREFIX = "monitor:latest:";

    private final StringRedisTemplate redisTemplate;
    private final Map<String, String> fallback = new ConcurrentHashMap<>();
    private volatile boolean redisAvailable = true;

    public LatestValueService(ObjectProvider<StringRedisTemplate> redisProvider) {
        this.redisTemplate = redisProvider.getIfAvailable();
    }

    public void put(String objectType, String objectId, String metricKey, long ts, double value) {
        String field = objectId + ":" + metricKey;
        String payload = ts + ":" + value;
        fallback.put(objectType + "|" + field, payload);
        if (redisTemplate == null || !redisAvailable) {
            return;
        }
        try {
            redisTemplate.opsForHash().put(KEY_PREFIX + objectType, field, payload);
        } catch (Exception ex) {
            redisAvailable = false;
            log.warn("redis unavailable for latest value cache, falling back to local map: {}", ex.getMessage());
        }
    }

    /**
     * Collection coverage per metric key for one object type: newest timestamp, number of reporting
     * objects and the object ids themselves (capped for display purposes).
     */
    public Map<String, Coverage> coverage(String objectType) {
        Map<String, Long> newest = new ConcurrentHashMap<>();
        Map<String, java.util.Set<String>> objects = new ConcurrentHashMap<>();
        String prefix = objectType + "|";
        for (Map.Entry<String, String> entry : fallback.entrySet()) {
            String key = entry.getKey();
            if (!key.startsWith(prefix)) {
                continue;
            }
            String field = key.substring(prefix.length());
            int colon = field.lastIndexOf(':');
            if (colon <= 0) {
                continue;
            }
            String objectId = field.substring(0, colon);
            String metricKey = field.substring(colon + 1);
            String[] parts = entry.getValue().split(":");
            long ts = 0L;
            try {
                ts = Long.parseLong(parts[0]);
            } catch (RuntimeException ex) {
                continue;
            }
            newest.merge(metricKey, ts, Math::max);
            objects.computeIfAbsent(metricKey, k -> ConcurrentHashMap.newKeySet()).add(objectId);
        }
        Map<String, Coverage> result = new ConcurrentHashMap<>();
        newest.forEach((metricKey, ts) -> {
            java.util.Set<String> ids = objects.getOrDefault(metricKey, java.util.Set.of());
            result.put(metricKey, new Coverage(metricKey, ts, ids.size(),
                    ids.stream().sorted().limit(20).toList()));
        });
        return result;
    }

    public record Coverage(String metricKey, long lastTimestamp, int objectCount, java.util.List<String> objectIds) {
    }

    public double[] get(String objectType, String objectId, String metricKey) {
        String field = objectId + ":" + metricKey;
        String payload = null;
        if (redisTemplate != null && redisAvailable) {
            try {
                Object raw = redisTemplate.opsForHash().get(KEY_PREFIX + objectType, field);
                payload = raw == null ? null : raw.toString();
            } catch (Exception ex) {
                redisAvailable = false;
            }
        }
        if (payload == null) {
            payload = fallback.get(objectType + "|" + field);
        }
        if (payload == null) {
            return null;
        }
        String[] parts = payload.split(":");
        if (parts.length != 2) {
            return null;
        }
        try {
            return new double[]{Double.parseDouble(parts[0]), Double.parseDouble(parts[1])};
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}