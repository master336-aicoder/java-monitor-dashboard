package com.gien.monitor.metric;

import com.gien.monitor.common.metric.MetricPoint;
import com.gien.monitor.dao.entity.Component;
import com.gien.monitor.dao.entity.Host;
import com.gien.monitor.dao.mapper.ComponentMapper;
import com.gien.monitor.dao.mapper.HostMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Maps the raw object identifier emitted by collectors to the platform entity id.
 *
 * <p>Collectors address objects by what they can observe (IP address, hostname, agent id),
 * while every query in the platform addresses objects by entity id. This component
 * translates the former into the latter so that agent, SSH, JDBC, Redis and HTTP
 * collectors all converge on the same series.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ObjectIdNormalizer {

    private static final long REFRESH_MILLIS = 30_000L;

    private static final Map<String, String> METRIC_TYPE_HINTS = new LinkedHashMap<>();

    static {
        METRIC_TYPE_HINTS.put("mysql.", "MYSQL");
        METRIC_TYPE_HINTS.put("redis.", "REDIS");
        METRIC_TYPE_HINTS.put("nginx.", "NGINX");
        METRIC_TYPE_HINTS.put("tomcat.", "TOMCAT");
        METRIC_TYPE_HINTS.put("kafka.", "KAFKA");
        METRIC_TYPE_HINTS.put("es.", "ELASTICSEARCH");
        METRIC_TYPE_HINTS.put("zookeeper.", "ZOOKEEPER");
        METRIC_TYPE_HINTS.put("nacos.", "NACOS");
        METRIC_TYPE_HINTS.put("rabbitmq.", "RABBITMQ");
        METRIC_TYPE_HINTS.put("oracle.", "ORACLE");
        METRIC_TYPE_HINTS.put("postgresql.", "POSTGRESQL");
    }

    private final HostMapper hostMapper;
    private final ComponentMapper componentMapper;

    private volatile Snapshot snapshot;

    /** Rewrites the object id of every point that can be resolved, keeping the rest untouched. */
    public List<MetricPoint> normalize(List<MetricPoint> points) {
        if (points == null || points.isEmpty()) {
            return points;
        }
        Snapshot current = snapshot();
        List<MetricPoint> result = new ArrayList<>(points.size());
        for (MetricPoint point : points) {
            String resolved = resolve(current, point.objectType(), point.objectId(), point.metricKey());
            result.add(resolved == null || resolved.equals(point.objectId())
                    ? point
                    : new MetricPoint(point.objectType(), resolved, point.metricKey(), point.timestamp(),
                            point.value(), point.labels() == null ? Map.of() : point.labels()));
        }
        return result;
    }

    private String resolve(Snapshot current, String objectType, String objectId, String metricKey) {
        if (objectId == null || objectId.isBlank()) {
            return null;
        }
        if ("HOST".equalsIgnoreCase(objectType)) {
            return resolveHost(current, objectId);
        }
        if ("COMPONENT".equalsIgnoreCase(objectType)) {
            return resolveComponent(current, objectId, metricKey);
        }
        return null;
    }

    private String resolveHost(Snapshot current, String objectId) {
        if (current.hostIds.contains(objectId)) {
            return null;
        }
        String byIp = current.hostByIp.get(objectId);
        if (byIp != null) {
            return byIp;
        }
        String byName = current.hostByHostname.get(objectId.toLowerCase(Locale.ROOT));
        if (byName != null) {
            return byName;
        }
        return current.hostByAgentId.get(objectId);
    }

    private String resolveComponent(Snapshot current, String objectId, String metricKey) {
        if (current.componentIds.contains(objectId)) {
            return null;
        }
        String ip = objectId;
        Integer port = null;
        int colon = objectId.lastIndexOf(':');
        if (colon > 0 && colon < objectId.length() - 1) {
            String tail = objectId.substring(colon + 1);
            if (tail.chars().allMatch(Character::isDigit)) {
                ip = objectId.substring(0, colon);
                port = Integer.valueOf(tail);
            }
        }
        String hostId = current.hostByIp.get(ip);
        if (hostId == null) {
            String byName = current.hostByHostname.get(ip.toLowerCase(Locale.ROOT));
            hostId = byName;
        }
        if (hostId == null) {
            return null;
        }
        List<Component> candidates = current.componentsByHost.get(hostId);
        if (candidates == null || candidates.isEmpty()) {
            return null;
        }
        List<Component> narrowed = new ArrayList<>();
        for (Component component : candidates) {
            if (port != null && port.equals(component.getPort())) {
                narrowed.add(component);
            }
        }
        if (narrowed.isEmpty()) {
            String hint = typeHint(metricKey);
            for (Component component : candidates) {
                if (hint != null && hint.equalsIgnoreCase(component.getCompType())) {
                    narrowed.add(component);
                }
            }
        }
        if (narrowed.isEmpty() && candidates.size() == 1) {
            narrowed.add(candidates.get(0));
        }
        return narrowed.size() == 1 ? String.valueOf(narrowed.get(0).getId()) : null;
    }

    private String typeHint(String metricKey) {
        if (metricKey == null) {
            return null;
        }
        String lower = metricKey.toLowerCase(Locale.ROOT);
        for (Map.Entry<String, String> entry : METRIC_TYPE_HINTS.entrySet()) {
            if (lower.startsWith(entry.getKey())) {
                return entry.getValue();
            }
        }
        return null;
    }

    private Snapshot snapshot() {
        Snapshot current = snapshot;
        long now = System.currentTimeMillis();
        if (current != null && now - current.loadedAt < REFRESH_MILLIS) {
            return current;
        }
        synchronized (this) {
            current = snapshot;
            if (current != null && now - current.loadedAt < REFRESH_MILLIS) {
                return current;
            }
            snapshot = load();
            return snapshot;
        }
    }

    private Snapshot load() {
        Snapshot current = new Snapshot(System.currentTimeMillis());
        List<Host> hosts = hostMapper.selectList(new LambdaQueryWrapper<Host>().eq(Host::getDeleted, 0));
        for (Host host : hosts) {
            String id = String.valueOf(host.getId());
            current.hostIds.add(id);
            if (host.getIp() != null && !host.getIp().isBlank()) {
                current.hostByIp.put(host.getIp().trim(), id);
            }
            if (host.getHostname() != null && !host.getHostname().isBlank()) {
                current.hostByHostname.put(host.getHostname().trim().toLowerCase(Locale.ROOT), id);
            }
            if (host.getAgentId() != null && !host.getAgentId().isBlank()) {
                current.hostByAgentId.put(host.getAgentId().trim(), id);
            }
        }
        List<Component> components = componentMapper.selectList(new LambdaQueryWrapper<>());
        for (Component component : components) {
            current.componentIds.add(String.valueOf(component.getId()));
            if (component.getHostId() == null) {
                continue;
            }
            current.componentsByHost
                    .computeIfAbsent(String.valueOf(component.getHostId()), key -> new ArrayList<>())
                    .add(component);
        }
        log.debug("object id index refreshed: {} hosts, {} components", hosts.size(), components.size());
        return current;
    }

    private static final class Snapshot {

        private final long loadedAt;
        private final java.util.Set<String> hostIds = new java.util.HashSet<>();
        private final java.util.Set<String> componentIds = new java.util.HashSet<>();
        private final Map<String, String> hostByIp = new HashMap<>();
        private final Map<String, String> hostByHostname = new HashMap<>();
        private final Map<String, String> hostByAgentId = new HashMap<>();
        private final Map<String, List<Component>> componentsByHost = new HashMap<>();

        private Snapshot(long loadedAt) {
            this.loadedAt = loadedAt;
        }
    }
}