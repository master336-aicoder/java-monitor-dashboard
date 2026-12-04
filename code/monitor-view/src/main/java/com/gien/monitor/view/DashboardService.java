package com.gien.monitor.view;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.gien.monitor.common.exception.BizException;
import com.gien.monitor.common.exception.ErrorCode;
import com.gien.monitor.common.metric.MetricPoint;
import com.gien.monitor.common.util.JsonUtils;
import com.gien.monitor.dao.entity.Dashboard;
import com.gien.monitor.dao.mapper.DashboardMapper;
import com.gien.monitor.metric.MetricQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private final DashboardMapper dashboardMapper;
    private final MetricQueryService metricQueryService;
    private final OverviewService overviewService;

    public List<Dashboard> list() {
        return dashboardMapper.selectList(new LambdaQueryWrapper<Dashboard>().orderByAsc(Dashboard::getId));
    }

    public Dashboard get(Long id) {
        Dashboard dashboard = dashboardMapper.selectById(id);
        if (dashboard == null) {
            throw BizException.of(ErrorCode.A0004, "dashboard not found");
        }
        return dashboard;
    }

    @Transactional
    public Dashboard save(Dashboard dashboard) {
        if (dashboard.getId() == null) {
            dashboard.setCreatedAt(LocalDateTime.now());
            dashboard.setUpdatedAt(LocalDateTime.now());
            dashboardMapper.insert(dashboard);
        } else {
            dashboard.setUpdatedAt(LocalDateTime.now());
            dashboardMapper.updateById(dashboard);
        }
        return dashboard;
    }

    @Transactional
    public void delete(Long id) {
        dashboardMapper.deleteById(id);
    }

    /**
     * Renders the panels of a dashboard. Each panel declares its own type; metric panels pull the
     * series from the metric store using the panel window.
     */
    public Map<String, Object> render(Long id, Long fromMs, Long toMs) {
        Dashboard dashboard = get(id);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("dashboard", dashboard);
        List<Map<String, Object>> panels = new ArrayList<>();
        List<Map<String, Object>> definitions = parsePanels(dashboard.getPanels());
        if (definitions.isEmpty()) {
            definitions = parsePanels(dashboard.getLayout());
        }
        long to = toMs == null ? System.currentTimeMillis() : toMs;
        long from = fromMs == null ? to - 3_600_000L : fromMs;
        Map<String, Object> overview = null;
        for (Map<String, Object> definition : definitions) {
            Map<String, Object> panel = new LinkedHashMap<>(definition);
            Map<String, Object> query = asMap(definition.get("query"));
            String kind = str(query.get("kind"));
            String field = str(query.get("field"));
            if ("overview".equals(kind) && field != null) {
                if (overview == null) {
                    overview = overviewService.overview();
                }
                Object value = lookup(overview, field);
                panel.put("value", value);
                panel.put("latest", value instanceof Number number ? number : null);
                if (value instanceof List<?> rows) {
                    panel.put("rows", rows);
                }
            }
            String metricKey = str(firstNonNull(definition.get("metricKey"), query.get("metricKey")));
            String objectType = str(firstNonNull(definition.get("objectType"), query.get("objectType"), "HOST"));
            String objectId = str(firstNonNull(definition.get("objectId"), query.get("objectId")));
            if (metricKey != null && objectId != null) {
                try {
                    List<MetricPoint> series = metricQueryService.series(objectType, objectId, metricKey, from, to, 600);
                    panel.put("series", series);
                    panel.put("latest", series.isEmpty() ? null : series.get(series.size() - 1).value());
                } catch (Exception ex) {
                    panel.put("error", ex.getMessage());
                }
            }
            panels.add(panel);
        }
        result.put("panels", panels);
        result.put("from", from);
        result.put("to", to);
        return result;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> parsePanels(String layout) {
        if (layout == null || layout.isBlank()) {
            return List.of();
        }
        try {
            Object parsed = JsonUtils.mapper().readValue(layout, Object.class);
            if (parsed instanceof Map<?, ?> map && map.get("panels") instanceof List<?> list) {
                List<Map<String, Object>> panels = new ArrayList<>();
                for (Object item : list) {
                    panels.add((Map<String, Object>) item);
                }
                return panels;
            }
            if (parsed instanceof List<?> list) {
                List<Map<String, Object>> panels = new ArrayList<>();
                for (Object item : list) {
                    panels.add((Map<String, Object>) item);
                }
                return panels;
            }
        } catch (Exception ignored) {
            // malformed layout yields an empty dashboard instead of a hard failure
        }
        return List.of();
    }

    private String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> asMap(Object value) {
        return value instanceof Map<?, ?> map ? (Map<String, Object>) map : Map.of();
    }

    private Object firstNonNull(Object... values) {
        for (Object value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    /** Resolves a dotted path such as {@code hosts.online} against the overview payload. */
    private Object lookup(Map<String, Object> source, String path) {
        Object current = source;
        for (String segment : path.split("\\.")) {
            if (!(current instanceof Map<?, ?> map)) {
                return null;
            }
            current = map.get(segment);
        }
        return current;
    }
}