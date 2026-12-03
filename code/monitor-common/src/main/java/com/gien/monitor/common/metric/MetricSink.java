package com.gien.monitor.common.metric;

import java.util.List;

/**
 * Receives collected metric points. Implemented by the metric ingestion service so that collector
 * plugins stay decoupled from the storage layer.
 */
public interface MetricSink {

    int accept(List<MetricPoint> points);
}