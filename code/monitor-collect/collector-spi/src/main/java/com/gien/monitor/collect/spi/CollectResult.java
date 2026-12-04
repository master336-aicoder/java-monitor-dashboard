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

    /**
     * Failed attempt that still carries evidence points, for example a reachability flag of zero, so
     * the failure is visible on the metric series and not only in the run log.
     */
    public static CollectResult fail(String errorCode, String message, long costMs, List<MetricPoint> points) {
        return new CollectResult(false, points == null ? new ArrayList<>() : new ArrayList<>(points),
                message, costMs, errorCode);
    }
}