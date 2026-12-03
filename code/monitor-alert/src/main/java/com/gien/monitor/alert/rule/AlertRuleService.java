package com.gien.monitor.alert.rule;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gien.monitor.common.api.PageResult;
import com.gien.monitor.common.exception.BizException;
import com.gien.monitor.common.exception.ErrorCode;
import com.gien.monitor.dao.entity.AlertRule;
import com.gien.monitor.dao.mapper.AlertRuleMapper;
import com.gien.monitor.domain.support.PageQuery;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AlertRuleService {

    private final AlertRuleMapper alertRuleMapper;

    public PageResult<AlertRule> page(PageQuery query, String ruleType, String level, Integer enabled) {
        LambdaQueryWrapper<AlertRule> wrapper = new LambdaQueryWrapper<AlertRule>()
                .eq(StringUtils.hasText(ruleType), AlertRule::getRuleType, ruleType)
                .eq(StringUtils.hasText(level), AlertRule::getLevel, level)
                .eq(enabled != null, AlertRule::getEnabled, enabled)
                .like(StringUtils.hasText(query.getKeyword()), AlertRule::getName, query.getKeyword())
                .orderByDesc(AlertRule::getId);
        Page<AlertRule> page = alertRuleMapper.selectPage(new Page<>(query.safePage(), query.safeSize()), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize());
    }

    public List<AlertRule> listEnabled() {
        return alertRuleMapper.selectList(new LambdaQueryWrapper<AlertRule>().eq(AlertRule::getEnabled, 1));
    }

    public List<AlertRule> listAll() {
        return alertRuleMapper.selectList(new LambdaQueryWrapper<AlertRule>().orderByDesc(AlertRule::getId));
    }

    public AlertRule get(Long id) {
        AlertRule rule = alertRuleMapper.selectById(id);
        if (rule == null) {
            throw BizException.of(ErrorCode.A4001);
        }
        return rule;
    }

    @Transactional
    public AlertRule create(AlertRule rule) {
        rule.setId(null);
        rule.setCreatedAt(LocalDateTime.now());
        rule.setUpdatedAt(LocalDateTime.now());
        if (rule.getEnabled() == null) {
            rule.setEnabled(1);
        }
        if (rule.getDurationSec() == null) {
            rule.setDurationSec(0);
        }
        if (rule.getLevel() == null) {
            rule.setLevel("P3");
        }
        alertRuleMapper.insert(rule);
        return rule;
    }

    @Transactional
    public AlertRule update(Long id, AlertRule patch) {
        get(id);
        patch.setId(id);
        patch.setCreatedAt(null);
        patch.setUpdatedAt(LocalDateTime.now());
        alertRuleMapper.updateById(patch);
        return get(id);
    }

    @Transactional
    public void delete(Long id) {
        get(id);
        alertRuleMapper.deleteById(id);
    }
}