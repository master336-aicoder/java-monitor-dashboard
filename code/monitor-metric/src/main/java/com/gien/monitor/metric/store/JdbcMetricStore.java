package com.gien.monitor.metric.store;

import com.gien.monitor.common.metric.MetricPoint;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class JdbcMetricStore implements MetricStore {

    private static final String INSERT_SQL =
            "INSERT INTO metric_raw (object_type, object_id, metric_key, ts, value, labels) VALUES (?, ?, ?, ?, ?, ?)";

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void writeBatch(List<MetricPoint> points) {
        if (points == null || points.isEmpty()) {
            return;
        }
        List<Object[]> args = new ArrayList<>(points.size());
        for (MetricPoint point : points) {
            args.add(new Object[]{
                    point.objectType(),
                    point.objectId(),
                    point.metricKey(),
                    new Timestamp(point.timestamp()),
                    point.value(),
                    labels(point)
            });
        }
        jdbcTemplate.batchUpdate(INSERT_SQL, args);
    }

    @Override
    public List<MetricPoint> queryRaw(String objectType, String objectId, String metricKey,
                                      long fromMs, long toMs, int limit) {
        String sql = "SELECT object_type, object_id, metric_key, ts, value, labels FROM metric_raw "
                + "WHERE object_type = ? AND object_id = ? AND metric_key = ? AND ts >= ? AND ts <= ? "
                + "ORDER BY ts ASC LIMIT ?";
        return jdbcTemplate.query(sql, (rs, rowNum) -> new MetricPoint(
                rs.getString("object_type"),
                rs.getString("object_id"),
                rs.getString("metric_key"),
                rs.getTimestamp("ts").getTime(),
                rs.getDouble("value"),
                Collections.emptyMap()
        ), objectType, objectId, metricKey, new Timestamp(fromMs), new Timestamp(toMs), limit);
    }

    @Override
    public List<MetricPoint> queryAgg(String table, String objectType, String objectId, String metricKey,
                                      long fromMs, long toMs, int limit) {
        String sql = "SELECT object_type, object_id, metric_key, ts, value_avg FROM " + table + " "
                + "WHERE object_type = ? AND object_id = ? AND metric_key = ? AND ts >= ? AND ts <= ? "
                + "ORDER BY ts ASC LIMIT ?";
        return jdbcTemplate.query(sql, (rs, rowNum) -> new MetricPoint(
                rs.getString("object_type"),
                rs.getString("object_id"),
                rs.getString("metric_key"),
                rs.getTimestamp("ts").getTime(),
                rs.getDouble("value_avg"),
                Collections.emptyMap()
        ), objectType, objectId, metricKey, new Timestamp(fromMs), new Timestamp(toMs), limit);
    }

    @Override
    public MetricPoint latest(String objectType, String objectId, String metricKey) {
        String sql = "SELECT object_type, object_id, metric_key, ts, value FROM metric_raw "
                + "WHERE object_type = ? AND object_id = ? AND metric_key = ? ORDER BY ts DESC LIMIT 1";
        List<MetricPoint> list = jdbcTemplate.query(sql, (rs, rowNum) -> new MetricPoint(
                rs.getString("object_type"),
                rs.getString("object_id"),
                rs.getString("metric_key"),
                rs.getTimestamp("ts").getTime(),
                rs.getDouble("value"),
                Collections.emptyMap()
        ), objectType, objectId, metricKey);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public List<MetricPoint> latestForObjects(String objectType, String metricKey, List<String> objectIds) {
        if (objectIds == null || objectIds.isEmpty()) {
            return List.of();
        }
        StringBuilder placeholders = new StringBuilder();
        for (int i = 0; i < objectIds.size(); i++) {
            placeholders.append(i == 0 ? "?" : ", ?");
        }
        // A correlated "ts = (SELECT MAX(ts) ...)" subquery is re-evaluated per candidate row and
        // degrades to a full index scan on every partition; the derived-table form resolves the
        // latest timestamp once per object and then joins back by (object_id, ts).
        String sql = "SELECT r.object_type, r.object_id, r.metric_key, r.ts, r.value FROM metric_raw r "
                + "JOIN (SELECT object_id, MAX(ts) AS mts FROM metric_raw "
                + "WHERE object_type = ? AND metric_key = ? AND object_id IN (" + placeholders + ") "
                + "GROUP BY object_id) t ON t.object_id = r.object_id AND t.mts = r.ts "
                + "WHERE r.object_type = ? AND r.metric_key = ?";
        List<Object> args = new ArrayList<>();
        args.add(objectType);
        args.add(metricKey);
        args.addAll(objectIds);
        args.add(objectType);
        args.add(metricKey);
        return jdbcTemplate.query(sql, (rs, rowNum) -> new MetricPoint(
                rs.getString("object_type"),
                rs.getString("object_id"),
                rs.getString("metric_key"),
                rs.getTimestamp("ts").getTime(),
                rs.getDouble("value"),
                Collections.emptyMap()
        ), args.toArray());
    }

    private String labels(MetricPoint point) {
        if (point.labels() == null || point.labels().isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        point.labels().forEach((k, v) -> {
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(k).append('=').append(v);
        });
        return sb.toString();
    }
}