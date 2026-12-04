package com.gien.monitor.collect.plugin;

import com.gien.monitor.collect.spi.CollectContext;
import com.gien.monitor.common.metric.MetricPoint;

import java.util.ArrayList;
import java.util.List;

/**
 * Small helpers shared by the collector plugins: safe parsing and metric point construction.
 */
final class PluginSupport {

    private PluginSupport() {
    }

    /** Metric owner: the resolved entity id when known, otherwise the raw target address. */
    static String objectId(CollectContext context) {
        String objectId = context.getObjectId();
        return objectId == null || objectId.isBlank() ? context.getTarget() : objectId;
    }

    static Builder builder(String objectType, String objectId) {
        return new Builder(objectType, objectId);
    }

    static Double parseDouble(String value) {
        if (value == null) {
            return null;
        }
        String cleaned = value.trim().replace("%", "").replace(",", "");
        if (cleaned.isEmpty()) {
            return null;
        }
        try {
            return Double.parseDouble(cleaned);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    static Long parseLong(String value) {
        Double parsed = parseDouble(value);
        return parsed == null ? null : parsed.longValue();
    }

    static final class Builder {

        private final String objectType;
        private final String objectId;
        private final long timestamp = System.currentTimeMillis();
        private final List<MetricPoint> points = new ArrayList<>();

        Builder(String objectType, String objectId) {
            this.objectType = objectType;
            this.objectId = objectId;
        }

        Builder add(String metricKey, Double value) {
            if (value != null && !value.isNaN() && !value.isInfinite()) {
                points.add(MetricPoint.of(objectType, objectId, metricKey, timestamp, value));
            }
            return this;
        }

        Builder add(String metricKey, Number value) {
            return value == null ? this : add(metricKey, value.doubleValue());
        }

        Builder addText(String metricKey, String value) {
            Double parsed = parseDouble(value);
            return parsed == null ? this : add(metricKey, parsed);
        }

        List<MetricPoint> build() {
            return points;
        }
    }
}