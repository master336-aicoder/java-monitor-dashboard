package com.gien.monitor.alert.engine;

import com.gien.monitor.dao.entity.Host;
import com.gien.monitor.dao.mapper.ComponentMapper;
import com.gien.monitor.dao.mapper.HostMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@org.springframework.stereotype.Component
@RequiredArgsConstructor
public class ObjectNameResolver {

    private static final long TTL_MS = 60_000L;

    private final HostMapper hostMapper;
    private final ComponentMapper componentMapper;
    private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();

    public String resolve(String objectType, String objectId) {
        String key = objectType + "|" + objectId;
        CacheEntry entry = cache.get(key);
        long now = System.currentTimeMillis();
        if (entry != null && now - entry.loadedAt < TTL_MS) {
            return entry.name;
        }
        String name = objectId;
        try {
            if ("HOST".equalsIgnoreCase(objectType)) {
                Host host = hostMapper.selectById(Long.valueOf(objectId));
                if (host != null) {
                    name = host.getHostname() + "(" + host.getIp() + ")";
                }
            } else if ("COMPONENT".equalsIgnoreCase(objectType)) {
                com.gien.monitor.dao.entity.Component component = componentMapper.selectById(Long.valueOf(objectId));
                if (component != null) {
                    name = component.getName();
                }
            }
        } catch (NumberFormatException ignored) {
            // objectId is not numeric, keep raw id
        }
        cache.put(key, new CacheEntry(name, now));
        return name;
    }

    private record CacheEntry(String name, long loadedAt) {
    }
}