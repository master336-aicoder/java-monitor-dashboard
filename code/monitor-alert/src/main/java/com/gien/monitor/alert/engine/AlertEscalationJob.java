package com.gien.monitor.alert.engine;

import com.gien.monitor.alert.event.AlertEventService;
import com.gien.monitor.alert.notify.NotifyDispatcher;
import com.gien.monitor.alert.rule.AlertRuleService;
import com.gien.monitor.dao.entity.AlertEvent;
import com.gien.monitor.dao.entity.AlertRule;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Raises the level of incidents that nobody acknowledged inside the rule's escalation window.
 * Runs every minute; the rule set is re-read on every pass because escalations are rare.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AlertEscalationJob {

    private final AlertEventService eventService;
    private final AlertRuleService ruleService;
    private final NotifyDispatcher notifyDispatcher;

    @Scheduled(fixedDelay = 60_000L, initialDelay = 45_000L)
    public void scan() {
        List<AlertEvent> candidates = eventService.listUnacknowledgedFiring();
        if (candidates.isEmpty()) {
            return;
        }
        Map<Long, AlertRule> rules = new HashMap<>();
        for (AlertRule rule : ruleService.listAll()) {
            rules.put(rule.getId(), rule);
        }
        LocalDateTime now = LocalDateTime.now();
        for (AlertEvent event : candidates) {
            AlertRule rule = rules.get(event.getRuleId());
            if (rule == null || rule.getEscalateMinutes() == null || rule.getEscalateMinutes() <= 0) {
                continue;
            }
            LocalDateTime base = event.getFiredAt() == null ? event.getFirstAt() : event.getFiredAt();
            if (base == null || base.plusMinutes(rule.getEscalateMinutes()).isAfter(now)) {
                continue;
            }
            String level = StringUtils.hasText(rule.getEscalateLevel())
                    ? rule.getEscalateLevel() : nextLevel(event.getLevel());
            try {
                eventService.escalate(event, level);
                notifyDispatcher.dispatch(event);
                log.info("alert event {} escalated to {}", event.getId(), level);
            } catch (Exception ex) {
                log.warn("escalation of event {} failed: {}", event.getId(), ex.getMessage());
            }
        }
    }

    private String nextLevel(String level) {
        if ("P4".equalsIgnoreCase(level)) {
            return "P3";
        }
        if ("P3".equalsIgnoreCase(level)) {
            return "P2";
        }
        return "P1";
    }
}