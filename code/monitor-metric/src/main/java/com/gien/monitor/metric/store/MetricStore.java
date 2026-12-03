package com.gien.monitor.metric.store;

import com.gien.monitor.common.metric.MetricPoint;

import java.util.List;

public interface MetricStore {

    void writeBatch(List<MetricPoint> points);

    List<MetricPoint> queryRaw(String objectType, String objectId, String metricKey, long fromMs, long toMs, int limit);

    List<MetricPoint> queryAgg(String table, String objectType, String objectId, String metricKey,
                               long fromMs, long toMs, int limit);

    MetricPoint latest(String objectType, String objectId, String metricKey);

    List<MetricPoint> latestForObjects(String objectType, String metricKey, List<String> objectIds);
}