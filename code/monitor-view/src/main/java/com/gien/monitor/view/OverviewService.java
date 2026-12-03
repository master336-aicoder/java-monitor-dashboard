package com.gien.monitor.view;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.gien.monitor.dao.entity.AlertEvent;
import com.gien.monitor.dao.entity.CollectTask;
import com.gien.monitor.dao.entity.Component;
import com.gien.monitor.dao.entity.Host;
import com.gien.monitor.dao.mapper.AlertEventMapper;
import com.gien.monitor.dao.mapper.CollectRunMapper;
import com.gien.monitor.dao.mapper.CollectTaskMapper;
import com.gien.monitor.dao.mapper.ComponentMapper;
import com.gien.monitor.dao.mapper.HostMapper;
import com.gien.monitor.metric.MetricQueryService;
import com.gien.monitor.common.metric.MetricPoint;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class OverviewService {

    private final HostMapper hostMapper;
    private final ComponentMapper componentMapper;
    private final AlertEventMapper alertEventMapper;
    private final CollectTaskMapper collectTaskMapper;
    private final CollectRunMapper collectRunMapper;
    private final MetricQueryService metricQueryService;

    public Map<String, Object> overview() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("hosts", hostStats());
        result.put("components", componentStats());
        result.put("alerts", alertStats());
        result.put("collection", collectionStats());
        result.put("topHosts", topHostsBy("cpu.usage", 5));
        result.put("recentAlerts", recentAlerts());
        result.put("generatedAt", LocalDateTime.now());
        return result;
    }

    private Map<String, Object> hostStats() {
        List<Host> hosts = hostMapper.selectList(new LambdaQueryWrapper<Host>().eq(Host::getDeleted, 0));
        long online = hosts.stream().filter(h -> "ONLINE".equalsIgnoreCase(h.getStatus())).count();
        long offline = hosts.stream().filter(h -> "OFFLINE".equalsIgnoreCase(h.getStatus())).count();
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("total", hosts.size());
        stats.put("online", online);
        stats.put("offline", offline);
        stats.put("unknown", hosts.size() - online - offline);
        Map<String, Long> byOs = new LinkedHashMap<>();
        for (Host host : hosts) {
            byOs.merge(host.getOsType() == null ? "UNKNOWN" : host.getOsType(), 1L, Long::sum);
        }
        stats.put("byOsType", byOs);
        return stats;
    }

    private Map<String, Object> componentStats() {
        List<Component> components = componentMapper.selectList(new LambdaQueryWrapper<Component>());
        long running = components.stream().filter(c -> "RUNNING".equalsIgnoreCase(c.getStatus())).count();
        Map<String, Long> byType = new LinkedHashMap<>();
        for (Component component : components) {
            byType.merge(component.getCompType() == null ? "UNKNOWN" : component.getCompType(), 1L, Long::sum);
        }
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("total", components.size());
        stats.put("running", running);
        stats.put("stopped", components.size() - running);
        stats.put("byType", byType);
        return stats;
    }

    private Map<String, Object> alertStats() {
        List<AlertEvent> active = alertEventMapper.selectList(new LambdaQueryWrapper<AlertEvent>()
                .in(AlertEvent::getStatus, "PENDING", "FIRING", "ACK"));
        Map<String, Long> byLevel = new LinkedHashMap<>();
        byLevel.put("P1", 0L);
        byLevel.put("P2", 0L);
        byLevel.put("P3", 0L);
        byLevel.put("P4", 0L);
        for (AlertEvent event : active) {
            byLevel.merge(event.getLevel() == null ? "P4" : event.getLevel(), 1L, Long::sum);
        }
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("active", active.size());
        stats.put("byLevel", byLevel);
        return stats;
    }

    private Map<String, Object> collectionStats() {
        List<CollectTask> tasks = collectTaskMapper.selectList(new LambdaQueryWrapper<>());
        long enabled = tasks.stream().filter(t -> t.getEnabled() != null && t.getEnabled() == 1).count();
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("tasks", tasks.size());
        stats.put("enabled", enabled);
        com.gien.monitor.dao.entity.CollectRun lastRun = collectRunMapper.selectOne(
                new LambdaQueryWrapper<com.gien.monitor.dao.entity.CollectRun>()
                        .orderByDesc(com.gien.monitor.dao.entity.CollectRun::getStartedAt).last("limit 1"));
        stats.put("lastRunAt", lastRun == null ? null : lastRun.getStartedAt());
        return stats;
    }

    private List<Map<String, Object>> topHostsBy(String metricKey, int limit) {
        List<Host> hosts = hostMapper.selectList(new LambdaQueryWrapper<Host>().eq(Host::getDeleted, 0));
        List<String> ids = new ArrayList<>();
        Map<String, Host> index = new LinkedHashMap<>();
        for (Host host : hosts) {
            ids.add(String.valueOf(host.getId()));
            index.put(String.valueOf(host.getId()), host);
        }
        List<MetricPoint> points = metricQueryService.latestBatch("HOST", metricKey, ids);
        List<Map<String, Object>> rows = new ArrayList<>();
        for (MetricPoint point : points) {
            Host host = index.get(point.objectId());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("hostId", point.objectId());
            row.put("hostname", host == null ? point.objectId() : host.getHostname());
            row.put("ip", host == null ? null : host.getIp());
            row.put("value", point.value());
            row.put("ts", point.timestamp());
            rows.add(row);
        }
        rows.sort(Comparator.comparingDouble((Map<String, Object> row) -> (Double) row.get("value")).reversed());
        return rows.size() > limit ? rows.subList(0, limit) : rows;
    }

    private List<AlertEvent> recentAlerts() {
        return alertEventMapper.selectList(new LambdaQueryWrapper<AlertEvent>()
                .orderByDesc(AlertEvent::getLastAt).last("limit 5"));
    }
}