package com.gien.monitor.metric;

import com.gien.monitor.common.metric.MetricPoint;
import com.gien.monitor.metric.event.MetricIngestedEvent;
import com.gien.monitor.metric.latest.LatestValueService;
import com.gien.monitor.metric.store.MetricStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class MetricIngestService implements com.gien.monitor.common.metric.MetricSink {

    private static final int MAX_BATCH = 5000;

    private final MetricStore metricStore;
    private final LatestValueService latestValueService;
    private final ObjectIdNormalizer objectIdNormalizer;
    private final ApplicationEventPublisher eventPublisher;
    private final MetricDefinitionService definitionService;

    /** Unknown metric keys are registered as disabled drafts at most once per key per JVM run. */
    private final java.util.Set<String> draftChecked = java.util.concurrent.ConcurrentHashMap.newKeySet();

    @Override
    public int accept(List<MetricPoint> points) {
        return ingest(points);
    }

    public int ingest(List<MetricPoint> points) {
        if (points == null || points.isEmpty()) {
            return 0;
        }
        List<MetricPoint> accepted = new ArrayList<>(points.size());
        for (MetricPoint point : objectIdNormalizer.normalize(points)) {
            if (point == null || point.metricKey() == null || point.objectId() == null) {
                continue;
            }
            if (point.timestamp() <= 0) {
                continue;
            }
            accepted.add(point);
        }
        registerUnknownDefinitions(accepted);
        int written = 0;
        for (int i = 0; i < accepted.size(); i += MAX_BATCH) {
            List<MetricPoint> chunk = accepted.subList(i, Math.min(i + MAX_BATCH, accepted.size()));
            metricStore.writeBatch(chunk);
            written += chunk.size();
            for (MetricPoint point : chunk) {
                latestValueService.put(point.objectType(), point.objectId(), point.metricKey(),
                        point.timestamp(), point.value());
            }
        }
        if (written > 0) {
            eventPublisher.publishEvent(new MetricIngestedEvent(accepted));
        }
        log.debug("ingested {} metric points", written);
        return written;
    }

    private void registerUnknownDefinitions(List<MetricPoint> points) {
        for (MetricPoint point : points) {
            String key = point.metricKey();
            if (!draftChecked.add(key)) {
                continue;
            }
            try {
                if (definitionService.registerDraft(key, point.objectType())) {
                    log.info("registered unknown metric key as draft: {} ({})", key, point.objectType());
                }
            } catch (Exception ex) {
                log.debug("register draft for {} failed: {}", key, ex.getMessage());
            }
        }
    }
}