package com.gien.monitor.metric;

import com.gien.monitor.common.exception.BizException;
import com.gien.monitor.common.exception.ErrorCode;
import com.gien.monitor.common.metric.MetricPoint;
import com.gien.monitor.metric.latest.LatestValueService;
import com.gien.monitor.metric.store.MetricStore;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class MetricQueryService {

    private static final long MINUTE = 60_000L;
    private static final long HOUR = 60 * MINUTE;
    private static final long DAY = 24 * HOUR;
    private static final long MAX_RANGE = 400L * DAY;

    private final MetricStore metricStore;
    private final LatestValueService latestValueService;

    public List<MetricPoint> series(String objectType, String objectId, String metricKey,
                                    long fromMs, long toMs, Integer maxPoints) {
        if (fromMs >= toMs) {
            throw BizException.of(ErrorCode.A0001, "from must be earlier than to");
        }
        if (toMs - fromMs > MAX_RANGE) {
            throw BizException.of(ErrorCode.A2002);
        }
        int limit = maxPoints == null || maxPoints <= 0 ? 2000 : Math.min(maxPoints, 5000);
        long span = toMs - fromMs;
        List<MetricPoint> points;
        if (span <= 6 * HOUR) {
            points = metricStore.queryRaw(objectType, objectId, metricKey, fromMs, toMs, limit * 4);
        } else if (span <= 3 * DAY) {
            points = metricStore.queryAgg("metric_1m", objectType, objectId, metricKey, fromMs, toMs, limit * 2);
        } else if (span <= 40 * DAY) {
            points = metricStore.queryAgg("metric_5m", objectType, objectId, metricKey, fromMs, toMs, limit * 2);
        } else {
            points = metricStore.queryAgg("metric_1h", objectType, objectId, metricKey, fromMs, toMs, limit * 2);
        }
        return downsample(points, limit);
    }

    public Map<String, Object> latest(String objectType, String objectId, List<String> metricKeys) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (String metricKey : metricKeys) {
            double[] cached = latestValueService.get(objectType, objectId, metricKey);
            if (cached != null) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("value", cached[1]);
                item.put("ts", (long) cached[0]);
                result.put(metricKey, item);
                continue;
            }
            MetricPoint point = metricStore.latest(objectType, objectId, metricKey);
            if (point != null) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("value", point.value());
                item.put("ts", point.timestamp());
                result.put(metricKey, item);
            }
        }
        return result;
    }

    public List<MetricPoint> latestBatch(String objectType, String metricKey, List<String> objectIds) {
        return metricStore.latestForObjects(objectType, metricKey, objectIds);
    }

    /**
     * Largest-Triangle-Three-Buckets downsampling; keeps the visual shape of the series while
     * bounding the number of points returned to the browser.
     */
    public List<MetricPoint> downsample(List<MetricPoint> points, int threshold) {
        if (points == null) {
            return List.of();
        }
        int size = points.size();
        if (threshold <= 2 || size <= threshold) {
            return points;
        }
        List<MetricPoint> sampled = new ArrayList<>(threshold);
        double every = (double) (size - 2) / (threshold - 2);
        int a = 0;
        sampled.add(points.get(0));
        for (int i = 0; i < threshold - 2; i++) {
            double avgRangeStart = Math.floor((i + 1) * every) + 1;
            double avgRangeEnd = Math.floor((i + 2) * every) + 1;
            int avgRangeEndIdx = (int) Math.min(avgRangeEnd, size);
            double avgX = 0;
            double avgY = 0;
            int count = 0;
            for (int j = (int) avgRangeStart; j < avgRangeEndIdx; j++) {
                avgX += points.get(j).timestamp();
                avgY += points.get(j).value();
                count++;
            }
            if (count > 0) {
                avgX /= count;
                avgY /= count;
            }
            int rangeOffs = (int) Math.floor(i * every) + 1;
            int rangeTo = (int) Math.floor((i + 1) * every) + 1;
            MetricPoint pointA = points.get(a);
            double maxArea = -1;
            int nextA = rangeOffs;
            for (int j = rangeOffs; j < Math.min(rangeTo, size); j++) {
                double area = Math.abs((pointA.timestamp() - avgX) * (points.get(j).value() - pointA.value())
                        - (pointA.timestamp() - points.get(j).timestamp()) * (avgY - pointA.value())) * 0.5;
                if (area > maxArea) {
                    maxArea = area;
                    nextA = j;
                }
            }
            sampled.add(points.get(nextA));
            a = nextA;
        }
        sampled.add(points.get(size - 1));
        return sampled;
    }
}