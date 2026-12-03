package com.gien.monitor.common.metric;

import java.util.Map;

public record MetricPoint(String objectType, String objectId, String metricKey, long timestamp, double value,
                          Map<String, String> labels) {

    public static MetricPoint of(String objectType, String objectId, String metricKey, long timestamp, double value) {
        return new MetricPoint(objectType, objectId, metricKey, timestamp, value, Map.of());
    }

    public MetricPoint withLabels(Map<String, String> labels) {
        return new MetricPoint(objectType, objectId, metricKey, timestamp, value, labels == null ? Map.of() : labels);
    }
}
