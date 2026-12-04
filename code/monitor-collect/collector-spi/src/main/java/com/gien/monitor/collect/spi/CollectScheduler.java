package com.gien.monitor.collect.spi;

import com.gien.monitor.common.metric.MetricPoint;
import com.gien.monitor.common.metric.MetricSink;
import com.gien.monitor.dao.entity.CollectRun;
import com.gien.monitor.dao.entity.CollectTask;
import com.gien.monitor.domain.collect.CollectTaskService;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.scheduling.support.CronTrigger;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;

/**
 * Registers one cron trigger per enabled collection task on a shared scheduler. Trigger metadata is
 * reloaded whenever a task is created, updated or deleted.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CollectScheduler {

    private final CollectTaskService taskService;
    private final PluginRegistry pluginRegistry;
    private final ThreadPoolTaskScheduler collectTaskScheduler;
    private final ObjectProvider<MetricSink> metricSink;
    private final CollectParamResolver paramResolver;
    private final CollectObjectResolver objectResolver;

    private final Map<Long, ScheduledFuture<?>> futures = new ConcurrentHashMap<>();

    /**
     * Registers every enabled task once the application context is ready, so tasks that already exist
     * in the database are scheduled without waiting for an explicit reload call.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void bootstrap() {
        try {
            reload();
        } catch (RuntimeException e) {
            log.warn("collection scheduler bootstrap failed: {}", e.getMessage());
        }
    }

    public synchronized void reload() {
        futures.values().forEach(future -> future.cancel(false));
        futures.clear();
        for (CollectTask task : taskService.listEnabled()) {
            schedule(task);
        }
        log.info("collection scheduler reloaded, {} tasks scheduled", futures.size());
    }

    public synchronized void reload(Long taskId) {
        ScheduledFuture<?> existing = futures.remove(taskId);
        if (existing != null) {
            existing.cancel(false);
        }
        CollectTask task = taskService.get(taskId);
        if (task.getEnabled() != null && task.getEnabled() == 1) {
            schedule(task);
        }
    }

    public synchronized void cancel(Long taskId) {
        ScheduledFuture<?> existing = futures.remove(taskId);
        if (existing != null) {
            existing.cancel(false);
        }
    }

    private void schedule(CollectTask task) {
        String cron = task.getCron();
        if (cron == null || cron.isBlank()) {
            log.warn("collection task {} has no cron expression, skipped", task.getId());
            return;
        }
        try {
            ScheduledFuture<?> future = collectTaskScheduler.schedule(() -> runQuietly(task.getId()),
                    new CronTrigger(cron));
            if (future != null) {
                futures.put(task.getId(), future);
            }
        } catch (Exception ex) {
            log.error("invalid cron expression '{}' for collection task {}", cron, task.getId(), ex);
        }
    }

    public void runQuietly(Long taskId) {
        try {
            run(taskId);
        } catch (Exception ex) {
            log.error("collection task {} failed", taskId, ex);
        }
    }

    public Map<String, Object> run(Long taskId) {
        CollectTask task = taskService.get(taskId);
        CollectorPlugin plugin = pluginRegistry.require(task.getPluginCode());
        String runId = LocalDateTime.now() + "-" + UUID.randomUUID().toString().substring(0, 8);
        CollectRun run = taskService.startRun(taskId, runId);
        long startedAt = System.currentTimeMillis();
        int success = 0;
        int failed = 0;
        List<MetricPoint> allPoints = new ArrayList<>();
        List<String> targets = splitTargets(task.getTargetExpr());
        Map<String, String> params = paramResolver.resolve(task.getParams());
        for (String target : targets) {
            Integer port = paramResolver.port(params);
            CollectContext context = CollectContext.builder()
                    .taskId(taskId)
                    .runId(runId)
                    .targetType(task.getTargetType())
                    .target(target)
                    .objectId(resolveObjectId(task, target, port))
                    .port(port)
                    .timeoutMs(task.getTimeoutMs() == null ? 5000 : task.getTimeoutMs())
                    .params(params)
                    .credentials(new HashMap<>())
                    .build();
            long targetStart = System.currentTimeMillis();
            try {
                CollectResult result = plugin.collect(context);
                int costMs = (int) (System.currentTimeMillis() - targetStart);
                allPoints.addAll(result.points());
                if (result.success()) {
                    success++;
                    taskService.log(runId, target, "SUCCESS", costMs, null, result.message());
                } else {
                    failed++;
                    taskService.log(runId, target, "FAILED", costMs, result.errorCode(), result.message());
                }
                objectResolver.touch(context.getObjectId(), result.success());
            } catch (Exception ex) {
                failed++;
                taskService.log(runId, target, "FAILED", (int) (System.currentTimeMillis() - targetStart),
                        "E5001", ex.getMessage());
                objectResolver.touch(context.getObjectId(), false);
            }
        }
        if (!allPoints.isEmpty()) {
            MetricSink sink = metricSink.getIfAvailable();
            if (sink != null) {
                sink.accept(allPoints);
            }
        }
        String status = failed == 0 ? "SUCCESS" : (success == 0 ? "FAILED" : "PARTIAL");
        taskService.finishRun(run, status, targets.size(), success, failed,
                "plugin=" + plugin.code() + ", points=" + allPoints.size());
        Map<String, Object> summary = new HashMap<>();
        summary.put("runId", runId);
        summary.put("total", targets.size());
        summary.put("success", success);
        summary.put("failed", failed);
        summary.put("points", allPoints.size());
        summary.put("costMs", System.currentTimeMillis() - startedAt);
        summary.put("status", status);
        return summary;
    }

    /**
     * Entity id the metrics belong to: an explicit {@code objectId} task parameter wins, otherwise
     * the target address is matched against registered hosts and components.
     */
    private String resolveObjectId(CollectTask task, String target, Integer port) {
        String explicit = task.getParams() == null ? null : paramResolver.resolve(task.getParams()).get("objectId");
        if (explicit != null && !explicit.isBlank()) {
            return explicit.trim();
        }
        return objectResolver.resolve(task.getTargetType(), target, port);
    }

    private List<String> splitTargets(String targetExpr) {
        List<String> targets = new ArrayList<>();
        if (targetExpr == null) {
            return targets;
        }
        for (String part : targetExpr.split("[,;\\s]+")) {
            if (!part.isBlank()) {
                targets.add(part.trim());
            }
        }
        return targets;
    }

    @PreDestroy
    public void shutdown() {
        futures.values().forEach(future -> future.cancel(false));
        futures.clear();
    }
}