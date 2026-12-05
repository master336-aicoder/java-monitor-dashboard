package com.gien.monitor.alert.event;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gien.monitor.common.api.PageResult;
import com.gien.monitor.common.exception.BizException;
import com.gien.monitor.common.exception.ErrorCode;
import com.gien.monitor.dao.entity.AlertEvent;
import com.gien.monitor.dao.entity.AlertEventAction;
import com.gien.monitor.dao.entity.AlertNotifyLog;
import com.gien.monitor.dao.mapper.AlertEventActionMapper;
import com.gien.monitor.dao.mapper.AlertEventMapper;
import com.gien.monitor.dao.mapper.AlertNotifyLogMapper;
import com.gien.monitor.domain.support.PageQuery;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Incident lifecycle: state transitions, operator actions (ack / assign / comment / close), the
 * per-incident timeline and the derived MTTA / MTTR figures.
 */
@Service
@RequiredArgsConstructor
public class AlertEventService {

    /** Actions accepted by {@link #record(Long, String, String, String)}. */
    public static final String ACTION_ACK = "ACK";
    public static final String ACTION_ASSIGN = "ASSIGN";
    public static final String ACTION_COMMENT = "COMMENT";
    public static final String ACTION_CLOSE = "CLOSE";
    public static final String ACTION_ESCALATE = "ESCALATE";
    public static final String ACTION_NOTIFY = "NOTIFY";
    public static final String ACTION_FIRE = "FIRE";
    public static final String ACTION_RESOLVE = "RESOLVE";

    private final AlertEventMapper alertEventMapper;
    private final AlertEventActionMapper actionMapper;
    private final AlertNotifyLogMapper notifyLogMapper;

    public PageResult<AlertEvent> page(PageQuery query, String status, String level, String objectType) {
        return page(query, status, level, objectType, null, null);
    }

    public PageResult<AlertEvent> page(PageQuery query, String status, String level, String objectType,
                                       String assignee, Boolean unacknowledged) {
        LambdaQueryWrapper<AlertEvent> wrapper = new LambdaQueryWrapper<AlertEvent>()
                .eq(StringUtils.hasText(status), AlertEvent::getStatus, status)
                .eq(StringUtils.hasText(level), AlertEvent::getLevel, level)
                .eq(StringUtils.hasText(objectType), AlertEvent::getObjectType, objectType)
                .eq(StringUtils.hasText(assignee), AlertEvent::getAssigneeName, assignee)
                .isNull(Boolean.TRUE.equals(unacknowledged), AlertEvent::getAckAt)
                .and(StringUtils.hasText(query.getKeyword()), w -> w
                        .like(AlertEvent::getRuleName, query.getKeyword())
                        .or().like(AlertEvent::getObjectName, query.getKeyword()))
                .orderByDesc(AlertEvent::getLastAt);
        Page<AlertEvent> page = alertEventMapper.selectPage(new Page<>(query.safePage(), query.safeSize()), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize());
    }

    public List<AlertEvent> listActive() {
        return alertEventMapper.selectList(new LambdaQueryWrapper<AlertEvent>()
                .in(AlertEvent::getStatus, "PENDING", "FIRING", "ACK")
                .orderByDesc(AlertEvent::getLastAt));
    }

    public AlertEvent get(Long id) {
        AlertEvent event = alertEventMapper.selectById(id);
        if (event == null) {
            throw BizException.of(ErrorCode.A4002);
        }
        return event;
    }

    public AlertEvent findOpen(Long ruleId, String objectId) {
        return alertEventMapper.selectOne(new LambdaQueryWrapper<AlertEvent>()
                .eq(AlertEvent::getRuleId, ruleId)
                .eq(AlertEvent::getObjectId, objectId)
                .in(AlertEvent::getStatus, "PENDING", "FIRING", "ACK")
                .orderByDesc(AlertEvent::getId)
                .last("limit 1"));
    }

    @Transactional
    public AlertEvent save(AlertEvent event) {
        if (event.getId() == null) {
            alertEventMapper.insert(event);
        } else {
            alertEventMapper.updateById(event);
        }
        return event;
    }

    /**
     * Most recent RESOLVED event for the same rule and object, used for flap
     * suppression: a new breach inside the window re-opens the same incident.
     */
    public AlertEvent findRecentResolved(Long ruleId, String objectId, LocalDateTime since) {
        return alertEventMapper.selectOne(new LambdaQueryWrapper<AlertEvent>()
                .eq(AlertEvent::getRuleId, ruleId)
                .eq(AlertEvent::getObjectId, objectId)
                .eq(AlertEvent::getStatus, "RESOLVED")
                .ge(AlertEvent::getCloseAt, since)
                .orderByDesc(AlertEvent::getId)
                .last("limit 1"));
    }

    /**
     * Removes an event that never reached FIRING: a PENDING breach that cleared
     * inside the rule duration is noise, not an alarm.
     */
    @Transactional
    public void discard(Long id) {
        alertEventMapper.deleteById(id);
        actionMapper.delete(new LambdaQueryWrapper<AlertEventAction>().eq(AlertEventAction::getEventId, id));
    }

    @Transactional
    public AlertEvent ack(Long id, String operator, String note) {
        AlertEvent event = get(id);
        if (!"FIRING".equals(event.getStatus()) && !"PENDING".equals(event.getStatus())) {
            throw BizException.of(ErrorCode.A0006, "event is not in an ackable state");
        }
        LocalDateTime now = LocalDateTime.now();
        event.setStatus("ACK");
        event.setAckAt(now);
        event.setAckBy(operator);
        event.setMttaSec((int) secondsBetween(event.getFiredAt() == null ? event.getFirstAt() : event.getFiredAt(), now));
        event.setUpdatedAt(now);
        alertEventMapper.updateById(event);
        record(id, ACTION_ACK, StringUtils.hasText(note) ? note : "认领告警", operator);
        return event;
    }

    @Transactional
    public AlertEvent assign(Long id, Long assigneeId, String assigneeName, String operator) {
        AlertEvent event = get(id);
        if (!StringUtils.hasText(assigneeName)) {
            throw BizException.of(ErrorCode.A0001, "assigneeName is required");
        }
        event.setAssigneeId(assigneeId);
        event.setAssigneeName(assigneeName);
        event.setUpdatedAt(LocalDateTime.now());
        alertEventMapper.updateById(event);
        record(id, ACTION_ASSIGN, "指派给 " + assigneeName, operator);
        return event;
    }

    @Transactional
    public AlertEvent comment(Long id, String content, String operator) {
        AlertEvent event = get(id);
        if (!StringUtils.hasText(content)) {
            throw BizException.of(ErrorCode.A0001, "content is required");
        }
        record(id, ACTION_COMMENT, content, operator);
        event.setUpdatedAt(LocalDateTime.now());
        alertEventMapper.updateById(event);
        return event;
    }

    @Transactional
    public AlertEvent close(Long id, String operator, String note) {
        AlertEvent event = get(id);
        LocalDateTime now = LocalDateTime.now();
        event.setStatus("CLOSED");
        event.setCloseAt(now);
        event.setCloseBy(operator);
        event.setCloseNote(note);
        event.setMttrSec((int) secondsBetween(event.getFirstAt(), now));
        event.setUpdatedAt(now);
        alertEventMapper.updateById(event);
        record(id, ACTION_CLOSE, StringUtils.hasText(note) ? note : "手动关闭", operator);
        return event;
    }

    /**
     * Marks a FIRING incident as escalated and records the level change.
     */
    @Transactional
    public AlertEvent escalate(AlertEvent event, String level) {
        event.setEscalateLevel(level);
        event.setEscalateAt(LocalDateTime.now());
        event.setLevel(level);
        event.setUpdatedAt(LocalDateTime.now());
        alertEventMapper.updateById(event);
        record(event.getId(), ACTION_ESCALATE, "未在时限内认领，升级为 " + level, "SYSTEM");
        return event;
    }

    /**
     * FIRING incidents that are still unacknowledged, the escalation scanner's input set.
     */
    public List<AlertEvent> listUnacknowledgedFiring() {
        return alertEventMapper.selectList(new LambdaQueryWrapper<AlertEvent>()
                .eq(AlertEvent::getStatus, "FIRING")
                .isNull(AlertEvent::getAckAt)
                .isNull(AlertEvent::getEscalateAt)
                .orderByAsc(AlertEvent::getFiredAt));
    }

    /** Appends one timeline row. Never throws: the timeline must not break the state machine. */
    @Transactional
    public void record(Long eventId, String action, String content, String operator) {
        if (eventId == null) {
            return;
        }
        AlertEventAction row = new AlertEventAction();
        row.setEventId(eventId);
        row.setAction(action);
        row.setContent(content == null ? null : (content.length() > 1000 ? content.substring(0, 1000) : content));
        row.setOperator(operator);
        row.setCreatedAt(LocalDateTime.now());
        actionMapper.insert(row);
    }

    public List<AlertEventAction> timeline(Long id) {
        get(id);
        return actionMapper.selectList(new LambdaQueryWrapper<AlertEventAction>()
                .eq(AlertEventAction::getEventId, id)
                .orderByAsc(AlertEventAction::getId));
    }

    public List<AlertNotifyLog> notifyLogs(Long id) {
        return notifyLogMapper.selectList(new LambdaQueryWrapper<AlertNotifyLog>()
                .eq(AlertNotifyLog::getEventId, id)
                .orderByDesc(AlertNotifyLog::getId));
    }

    /** Event, timeline and delivery log in one payload for the detail drawer. */
    public Map<String, Object> detail(Long id) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("event", get(id));
        result.put("timeline", timeline(id));
        result.put("notifyLogs", notifyLogs(id));
        return result;
    }

    public Map<String, Object> stats() {
        List<AlertEvent> active = listActive();
        Map<String, Long> byLevel = new LinkedHashMap<>();
        byLevel.put("P1", 0L);
        byLevel.put("P2", 0L);
        byLevel.put("P3", 0L);
        byLevel.put("P4", 0L);
        Map<String, Long> byStatus = new LinkedHashMap<>();
        long unacked = 0L;
        for (AlertEvent event : active) {
            byLevel.merge(event.getLevel() == null ? "P4" : event.getLevel(), 1L, Long::sum);
            byStatus.merge(event.getStatus(), 1L, Long::sum);
            if (event.getAckAt() == null) {
                unacked++;
            }
        }
        Map<String, Object> result = new HashMap<>();
        result.put("active", active.size());
        result.put("unacknowledged", unacked);
        result.put("byLevel", byLevel);
        result.put("byStatus", byStatus);
        result.put("latest", active.size() > 10 ? active.subList(0, 10) : active);
        return result;
    }

    private long secondsBetween(LocalDateTime from, LocalDateTime to) {
        if (from == null || to == null) {
            return 0L;
        }
        long seconds = Duration.between(from, to).getSeconds();
        return Math.max(seconds, 0L);
    }
}