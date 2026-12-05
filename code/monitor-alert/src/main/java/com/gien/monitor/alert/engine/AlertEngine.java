package com.gien.monitor.alert.engine;

import com.gien.monitor.alert.event.AlertEventService;
import com.gien.monitor.alert.event.AlertSilenceService;
import com.gien.monitor.alert.notify.NotifyDispatcher;
import com.gien.monitor.alert.rule.AlertRuleService;
import com.gien.monitor.common.metric.MetricPoint;
import com.gien.monitor.dao.entity.AlertEvent;
import com.gien.monitor.dao.entity.AlertRule;
import com.gien.monitor.metric.event.MetricIngestedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Evaluates every ingested sample against the enabled alert rules and drives the
 * OK -> PENDING -> FIRING -> RESOLVED state machine.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AlertEngine {

    /** A breach recurring inside this window re-opens the previous incident instead of creating a new one. */
    private static final long FLAP_WINDOW_MINUTES = 10L;

    private final AlertRuleService ruleService;
    private final AlertEventService eventService;
    private final ThresholdMatcher thresholdMatcher;
    private final ExpressionEvaluator expressionEvaluator;
    private final ObjectNameResolver nameResolver;
    private final NotifyDispatcher notifyDispatcher;
    private final AlertSilenceService silenceService;
    private final ApplicationEventPublisher eventPublisher;

    private final Map<String, Long> pendingSince = new ConcurrentHashMap<>();
    private volatile List<AlertRule> ruleCache = List.of();
    private volatile long ruleLoadedAt = 0L;

    @EventListener
    public void onMetricIngested(MetricIngestedEvent event) {
        List<AlertRule> rules = rules();
        if (rules.isEmpty()) {
            return;
        }
        for (MetricPoint point : event.points()) {
            for (AlertRule rule : rules) {
                if (!matchesTarget(rule, point)) {
                    continue;
                }
                try {
                    evaluate(rule, point);
                } catch (Exception ex) {
                    log.warn("evaluate rule {} for {} failed: {}", rule.getId(), point.metricKey(), ex.getMessage());
                }
            }
        }
    }

    private boolean matchesTarget(AlertRule rule, MetricPoint point) {
        if (rule.getMetricKey() == null || !rule.getMetricKey().equals(point.metricKey())) {
            return false;
        }
        if (rule.getObjectType() != null && !rule.getObjectType().isBlank()
                && !rule.getObjectType().equalsIgnoreCase(point.objectType())) {
            return false;
        }
        String scope = rule.getTargetScope();
        if (scope != null && !scope.isBlank() && !"*".equals(scope)) {
            return scope.contains(point.objectId());
        }
        return true;
    }

    private void evaluate(AlertRule rule, MetricPoint point) {
        if ("NO_DATA".equalsIgnoreCase(rule.getRuleType())) {
            return;
        }
        double threshold = rule.getThreshold() == null ? 0d : rule.getThreshold();
        boolean breach;
        if ("EXPRESSION".equalsIgnoreCase(rule.getRuleType())) {
            breach = expressionEvaluator.evaluate(rule.getExpr(), point.value(), threshold);
        } else {
            breach = thresholdMatcher.match(rule.getOperator(), point.value(), threshold);
        }
        String key = rule.getId() + "|" + point.objectId();
        if (!breach) {
            pendingSince.remove(key);
            AlertEvent open = eventService.findOpen(rule.getId(), point.objectId());
            if (open != null && !"ACK".equals(open.getStatus())) {
                if ("PENDING".equals(open.getStatus())) {
                    eventService.discard(open.getId());
                    return;
                }
                open.setStatus("RESOLVED");
                open.setCloseAt(LocalDateTime.now());
                open.setUpdatedAt(LocalDateTime.now());
                open.setLastAt(LocalDateTime.now());
                eventService.save(open);
                eventService.record(open.getId(), AlertEventService.ACTION_RESOLVE, "指标恢复正常，告警自动恢复", "SYSTEM");
                eventPublisher.publishEvent(new AlertChangedEvent("RESOLVED", open));
            }
            return;
        }
        // A maintenance window records the breach but suppresses notification: the incident stays
        // visible in the console and is flagged as silenced.
        boolean silenced = isSilenced(rule.getId(), point.objectType(), point.objectId(), point.metricKey());
        long now = System.currentTimeMillis();
        long duration = (rule.getDurationSec() == null ? 0 : rule.getDurationSec()) * 1000L;
        Long since = pendingSince.putIfAbsent(key, now);
        long firstBreach = since == null ? now : since;
        AlertEvent open = eventService.findOpen(rule.getId(), point.objectId());
        if (open == null) {
            AlertEvent recent = eventService.findRecentResolved(rule.getId(), point.objectId(),
                    LocalDateTime.now().minusMinutes(FLAP_WINDOW_MINUTES));
            if (recent != null) {
                recent.setStatus(duration > 0 ? "PENDING" : "FIRING");
                recent.setValue(point.value());
                recent.setThreshold(threshold);
                recent.setLastAt(LocalDateTime.now());
                recent.setUpdatedAt(LocalDateTime.now());
                recent.setCloseAt(null);
                recent.setSilenced(silenced ? 1 : 0);
                recent.setNotifyCount((recent.getNotifyCount() == null ? 0 : recent.getNotifyCount()) + 1);
                if ("FIRING".equals(recent.getStatus())) {
                    recent.setFiredAt(LocalDateTime.now());
                }
                eventService.save(recent);
                eventPublisher.publishEvent(new AlertChangedEvent(recent.getStatus(), recent));
                if ("FIRING".equals(recent.getStatus())) {
                    eventService.record(recent.getId(), AlertEventService.ACTION_FIRE, "指标再次越界，告警重新打开", "SYSTEM");
                    if (!silenced) {
                        notifyDispatcher.dispatch(recent);
                    }
                }
                return;
            }
            open = new AlertEvent();
            open.setRuleId(rule.getId());
            open.setRuleName(rule.getName());
            open.setObjectType(point.objectType());
            open.setObjectId(point.objectId());
            open.setObjectName(nameResolver.resolve(point.objectType(), point.objectId()));
            open.setMetricKey(point.metricKey());
            open.setLevel(rule.getLevel());
            open.setStatus(duration > 0 ? "PENDING" : "FIRING");
            open.setValue(point.value());
            open.setThreshold(threshold);
            open.setFirstAt(LocalDateTime.now());
            open.setLastAt(LocalDateTime.now());
            open.setNotifyCount(0);
            open.setSilenced(silenced ? 1 : 0);
            open.setCreatedAt(LocalDateTime.now());
            open.setUpdatedAt(LocalDateTime.now());
            if ("FIRING".equals(open.getStatus())) {
                open.setFiredAt(LocalDateTime.now());
            }
            eventService.save(open);
            eventPublisher.publishEvent(new AlertChangedEvent(open.getStatus(), open));
            if ("FIRING".equals(open.getStatus())) {
                eventService.record(open.getId(), AlertEventService.ACTION_FIRE, "指标越界触发告警", "SYSTEM");
                if (!silenced) {
                    notifyDispatcher.dispatch(open);
                }
            }
            return;
        }
        open.setValue(point.value());
        open.setLastAt(LocalDateTime.now());
        open.setUpdatedAt(LocalDateTime.now());
        if ("PENDING".equals(open.getStatus()) && now - firstBreach >= duration) {
            open.setStatus("FIRING");
            open.setFiredAt(LocalDateTime.now());
            open.setSilenced(silenced ? 1 : 0);
            eventService.save(open);
            eventService.record(open.getId(), AlertEventService.ACTION_FIRE, "持续越界超过持续时长，告警触发", "SYSTEM");
            eventPublisher.publishEvent(new AlertChangedEvent("FIRING", open));
            if (!silenced) {
                notifyDispatcher.dispatch(open);
            }
            return;
        }
        eventService.save(open);
    }

    private boolean isSilenced(Long ruleId, String objectType, String objectId, String metricKey) {
        try {
            return silenceService.isSilenced(ruleId, objectType, objectId, metricKey);
        } catch (Exception ex) {
            log.warn("silence lookup for rule {} failed: {}", ruleId, ex.getMessage());
            return false;
        }
    }

    private List<AlertRule> rules() {
        long now = System.currentTimeMillis();
        if (now - ruleLoadedAt > 30_000L) {
            ruleCache = ruleService.listEnabled();
            ruleLoadedAt = now;
        }
        return ruleCache;
    }

    public void invalidateRuleCache() {
        ruleLoadedAt = 0L;
    }
}