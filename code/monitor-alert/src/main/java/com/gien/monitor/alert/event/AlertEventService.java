package com.gien.monitor.alert.event;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gien.monitor.common.api.PageResult;
import com.gien.monitor.common.exception.BizException;
import com.gien.monitor.common.exception.ErrorCode;
import com.gien.monitor.dao.entity.AlertEvent;
import com.gien.monitor.dao.mapper.AlertEventMapper;
import com.gien.monitor.domain.support.PageQuery;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AlertEventService {

    private final AlertEventMapper alertEventMapper;

    public PageResult<AlertEvent> page(PageQuery query, String status, String level, String objectType) {
        LambdaQueryWrapper<AlertEvent> wrapper = new LambdaQueryWrapper<AlertEvent>()
                .eq(StringUtils.hasText(status), AlertEvent::getStatus, status)
                .eq(StringUtils.hasText(level), AlertEvent::getLevel, level)
                .eq(StringUtils.hasText(objectType), AlertEvent::getObjectType, objectType)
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
    }

    @Transactional
    public AlertEvent ack(Long id, String operator) {
        AlertEvent event = get(id);
        if (!"FIRING".equals(event.getStatus()) && !"PENDING".equals(event.getStatus())) {
            throw BizException.of(ErrorCode.A0006, "event is not in an ackable state");
        }
        event.setStatus("ACK");
        event.setAckAt(LocalDateTime.now());
        event.setAckBy(operator);
        event.setUpdatedAt(LocalDateTime.now());
        alertEventMapper.updateById(event);
        return event;
    }

    @Transactional
    public AlertEvent close(Long id, String operator, String note) {
        AlertEvent event = get(id);
        event.setStatus("CLOSED");
        event.setCloseAt(LocalDateTime.now());
        event.setCloseBy(operator);
        event.setCloseNote(note);
        event.setUpdatedAt(LocalDateTime.now());
        alertEventMapper.updateById(event);
        return event;
    }

    public Map<String, Object> stats() {
        List<AlertEvent> active = listActive();
        Map<String, Long> byLevel = new LinkedHashMap<>();
        byLevel.put("P1", 0L);
        byLevel.put("P2", 0L);
        byLevel.put("P3", 0L);
        byLevel.put("P4", 0L);
        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (AlertEvent event : active) {
            byLevel.merge(event.getLevel() == null ? "P4" : event.getLevel(), 1L, Long::sum);
            byStatus.merge(event.getStatus(), 1L, Long::sum);
        }
        Map<String, Object> result = new HashMap<>();
        result.put("active", active.size());
        result.put("byLevel", byLevel);
        result.put("byStatus", byStatus);
        result.put("latest", active.size() > 10 ? active.subList(0, 10) : active);
        return result;
    }
}