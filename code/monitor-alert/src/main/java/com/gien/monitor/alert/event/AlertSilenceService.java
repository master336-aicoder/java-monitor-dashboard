package com.gien.monitor.alert.event;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.gien.monitor.common.exception.BizException;
import com.gien.monitor.common.exception.ErrorCode;
import com.gien.monitor.dao.entity.AlertSilence;
import com.gien.monitor.dao.mapper.AlertSilenceMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Maintenance windows that mute alert evaluation for a rule / object / metric combination.
 */
@Service
@RequiredArgsConstructor
public class AlertSilenceService {

    private final AlertSilenceMapper silenceMapper;

    public List<AlertSilence> list() {
        return silenceMapper.selectList(new LambdaQueryWrapper<AlertSilence>()
                .orderByDesc(AlertSilence::getId));
    }

    public AlertSilence get(Long id) {
        AlertSilence silence = silenceMapper.selectById(id);
        if (silence == null) {
            throw BizException.of(ErrorCode.A4005);
        }
        return silence;
    }

    @Transactional
    public AlertSilence save(AlertSilence silence, String operator) {
        if (silence.getStartAt() == null || silence.getEndAt() == null) {
            throw BizException.of(ErrorCode.A0001, "startAt and endAt are required");
        }
        if (!silence.getEndAt().isAfter(silence.getStartAt())) {
            throw BizException.of(ErrorCode.A0001, "endAt must be after startAt");
        }
        if (silence.getEnabled() == null) {
            silence.setEnabled(1);
        }
        if (silence.getId() == null) {
            silence.setCreatedBy(operator);
            silence.setCreatedAt(LocalDateTime.now());
            silenceMapper.insert(silence);
        } else {
            get(silence.getId());
            silenceMapper.updateById(silence);
        }
        return silence;
    }

    @Transactional
    public void delete(Long id) {
        get(id);
        silenceMapper.deleteById(id);
    }

    /**
     * True when an active silence window covers the given rule / object / metric at this instant.
     */
    public boolean isSilenced(Long ruleId, String objectType, String objectId, String metricKey) {
        LocalDateTime now = LocalDateTime.now();
        List<AlertSilence> silences = silenceMapper.selectList(new LambdaQueryWrapper<AlertSilence>()
                .and(w -> w.eq(AlertSilence::getRuleId, ruleId).or().isNull(AlertSilence::getRuleId))
                .le(AlertSilence::getStartAt, now)
                .ge(AlertSilence::getEndAt, now));
        for (AlertSilence silence : silences) {
            if (silence.getEnabled() != null && silence.getEnabled() == 0) {
                continue;
            }
            if (StringUtils.hasText(silence.getObjectType())
                    && !silence.getObjectType().equalsIgnoreCase(objectType)) {
                continue;
            }
            if (StringUtils.hasText(silence.getMetricKey())
                    && (metricKey == null || !metricKey.startsWith(silence.getMetricKey()))) {
                continue;
            }
            String expr = silence.getObjectExpr();
            if (!StringUtils.hasText(expr) || "*".equals(expr) || (objectId != null && expr.contains(objectId))) {
                return true;
            }
        }
        return false;
    }
}