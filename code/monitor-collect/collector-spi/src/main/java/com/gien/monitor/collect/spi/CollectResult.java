package com.gien.monitor.collect.spi;

import com.gien.monitor.common.metric.MetricPoint;

import java.util.ArrayList;
import java.util.List;

public record CollectResult(boolean success, List<MetricPoint> points, String message, long costMs,
                            String errorCode) {

    public static CollectResult ok(List<MetricPoint> points, long costMs) {
        return new CollectResult(true, points == null ? List.of() : points,
                "collected " + (points == null ? 0 : points.size()) + " points", costMs, null);
    }

    public static CollectResult fail(String errorCode, String message, long costMs) {
        return new CollectResult(false, new ArrayList<>(), message, costMs, errorCode);
    }
}