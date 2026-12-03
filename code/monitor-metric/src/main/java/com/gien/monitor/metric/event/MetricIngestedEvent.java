package com.gien.monitor.metric.event;

import com.gien.monitor.common.metric.MetricPoint;

import java.util.List;

public record MetricIngestedEvent(List<MetricPoint> points) {
}