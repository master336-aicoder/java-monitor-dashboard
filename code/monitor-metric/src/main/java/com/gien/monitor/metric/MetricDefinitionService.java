package com.gien.monitor.metric;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gien.monitor.common.api.PageResult;
import com.gien.monitor.common.exception.BizException;
import com.gien.monitor.common.exception.ErrorCode;
import com.gien.monitor.dao.entity.AlertRule;
import com.gien.monitor.dao.entity.MetricDefinition;
import com.gien.monitor.dao.mapper.AlertRuleMapper;
import com.gien.monitor.dao.mapper.MetricDefinitionMapper;
import com.gien.monitor.domain.support.PageQuery;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class MetricDefinitionService {

    public static final String SOURCE_SEED = "SEED";
    public static final String SOURCE_MANUAL = "MANUAL";
    public static final String SOURCE_AUTO = "AUTO";

    private final MetricDefinitionMapper metricDefinitionMapper;
    private final AlertRuleMapper alertRuleMapper;
    private final Map<String, MetricDefinition> cache = new ConcurrentHashMap<>();

    public PageResult<MetricDefinition> page(PageQuery query, String category, String objectType,
                                             Integer enabled, String source) {
        LambdaQueryWrapper<MetricDefinition> wrapper = new LambdaQueryWrapper<MetricDefinition>()
                .eq(StringUtils.hasText(category), MetricDefinition::getCategory, category)
                .eq(StringUtils.hasText(objectType), MetricDefinition::getObjectType, objectType)
                .eq(enabled != null, MetricDefinition::getEnabled, enabled)
                .eq(StringUtils.hasText(source), MetricDefinition::getSource, source)
                .and(StringUtils.hasText(query.getKeyword()), w -> w
                        .like(MetricDefinition::getMetricKey, query.getKeyword())
                        .or().like(MetricDefinition::getName, query.getKeyword()))
                .orderByAsc(MetricDefinition::getId);
        Page<MetricDefinition> page = metricDefinitionMapper.selectPage(
                new Page<>(query.safePage(), query.safeSize()), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize());
    }

    public List<MetricDefinition> listAll() {
        return metricDefinitionMapper.selectList(
                new LambdaQueryWrapper<MetricDefinition>().orderByAsc(MetricDefinition::getId));
    }

    /**
     * Catalog grouped by object type then category, used by the metric catalog view.
     */
    public List<Map<String, Object>> catalog(String objectType, Integer enabled) {
        List<MetricDefinition> definitions = metricDefinitionMapper.selectList(
                new LambdaQueryWrapper<MetricDefinition>()
                        .eq(StringUtils.hasText(objectType), MetricDefinition::getObjectType, objectType)
                        .eq(enabled != null, MetricDefinition::getEnabled, enabled)
                        .orderByAsc(MetricDefinition::getObjectType)
                        .orderByAsc(MetricDefinition::getCategory)
                        .orderByAsc(MetricDefinition::getMetricKey));
        Map<String, Map<String, List<MetricDefinition>>> grouped = new LinkedHashMap<>();
        for (MetricDefinition definition : definitions) {
            String type = definition.getObjectType() == null ? "HOST" : definition.getObjectType();
            String category = StringUtils.hasText(definition.getCategory()) ? definition.getCategory() : "其他";
            grouped.computeIfAbsent(type, key -> new LinkedHashMap<>())
                    .computeIfAbsent(category, key -> new ArrayList<>())
                    .add(definition);
        }
        List<Map<String, Object>> result = new ArrayList<>();
        grouped.forEach((type, categories) -> {
            List<Map<String, Object>> categoryNodes = new ArrayList<>();
            int total = 0;
            for (Map.Entry<String, List<MetricDefinition>> entry : categories.entrySet()) {
                total += entry.getValue().size();
                categoryNodes.add(Map.of("category", entry.getKey(), "metrics", entry.getValue()));
            }
            result.add(Map.of("objectType", type, "total", total, "categories", categoryNodes));
        });
        return result;
    }

    public List<String> categories() {
        return metricDefinitionMapper.selectList(new LambdaQueryWrapper<MetricDefinition>()
                        .select(MetricDefinition::getCategory)
                        .isNotNull(MetricDefinition::getCategory))
                .stream()
                .map(MetricDefinition::getCategory)
                .filter(StringUtils::hasText)
                .distinct()
                .sorted()
                .toList();
    }

    public MetricDefinition get(Long id) {
        MetricDefinition definition = metricDefinitionMapper.selectById(id);
        if (definition == null) {
            throw BizException.of(ErrorCode.A0004, "指标定义不存在");
        }
        return definition;
    }

    public MetricDefinition find(String metricKey) {
        MetricDefinition cached = cache.get(metricKey);
        if (cached != null) {
            return cached;
        }
        MetricDefinition definition = metricDefinitionMapper.selectOne(
                new LambdaQueryWrapper<MetricDefinition>()
                        .eq(MetricDefinition::getMetricKey, metricKey).last("limit 1"));
        if (definition != null) {
            cache.put(metricKey, definition);
        }
        return definition;
    }

    public MetricDefinition save(MetricDefinition definition) {
        if (!StringUtils.hasText(definition.getMetricKey())) {
            throw BizException.of(ErrorCode.A0001, "指标键不能为空");
        }
        MetricDefinition existing = metricDefinitionMapper.selectOne(
                new LambdaQueryWrapper<MetricDefinition>()
                        .eq(MetricDefinition::getMetricKey, definition.getMetricKey()).last("limit 1"));
        if (definition.getId() == null) {
            if (existing != null) {
                throw BizException.of(ErrorCode.A0006, "指标键已存在：" + definition.getMetricKey());
            }
            if (!StringUtils.hasText(definition.getObjectType())) {
                definition.setObjectType("HOST");
            }
            if (definition.getEnabled() == null) {
                definition.setEnabled(1);
            }
            if (!StringUtils.hasText(definition.getSource())) {
                definition.setSource(SOURCE_MANUAL);
            }
            definition.setCreatedAt(LocalDateTime.now());
            metricDefinitionMapper.insert(definition);
        } else {
            if (existing != null && !existing.getId().equals(definition.getId())) {
                throw BizException.of(ErrorCode.A0006, "指标键已存在：" + definition.getMetricKey());
            }
            MetricDefinition current = get(definition.getId());
            definition.setUpdatedAt(LocalDateTime.now());
            metricDefinitionMapper.updateById(definition);
            cache.remove(current.getMetricKey());
        }
        cache.remove(definition.getMetricKey());
        return definition;
    }

    public MetricDefinition setEnabled(Long id, boolean enabled) {
        MetricDefinition definition = get(id);
        MetricDefinition patch = new MetricDefinition();
        patch.setId(id);
        patch.setEnabled(enabled ? 1 : 0);
        patch.setUpdatedAt(LocalDateTime.now());
        metricDefinitionMapper.updateById(patch);
        cache.remove(definition.getMetricKey());
        return get(id);
    }

    /**
     * Deleting a definition that an alert rule still references would silently break that rule, so the
     * reference is reported to the caller instead.
     */
    public void delete(Long id) {
        MetricDefinition definition = get(id);
        List<AlertRule> rules = alertRuleMapper.selectList(new LambdaQueryWrapper<AlertRule>()
                .eq(AlertRule::getMetricKey, definition.getMetricKey()));
        if (!rules.isEmpty()) {
            String names = rules.stream().map(AlertRule::getName).limit(3)
                    .reduce((left, right) -> left + "、" + right).orElse("");
            throw BizException.of(ErrorCode.A0006,
                    "指标被 " + rules.size() + " 条告警规则引用（" + names + "），请先调整规则或改为停用");
        }
        metricDefinitionMapper.deleteById(id);
        cache.remove(definition.getMetricKey());
    }

    /**
     * Registers an unknown metric key as a disabled draft so operators can confirm or discard it later.
     * Returns true when a new draft row was created.
     */
    public boolean registerDraft(String metricKey, String objectType) {
        if (!StringUtils.hasText(metricKey) || find(metricKey) != null) {
            return false;
        }
        MetricDefinition draft = new MetricDefinition();
        draft.setMetricKey(metricKey);
        draft.setName(metricKey);
        draft.setCategory(categoryOf(metricKey));
        draft.setObjectType(StringUtils.hasText(objectType) ? objectType : "HOST");
        draft.setValueType("GAUGE");
        draft.setEnabled(0);
        draft.setSource(SOURCE_AUTO);
        draft.setRemark("采集端上报的未知指标，待确认");
        draft.setCreatedAt(LocalDateTime.now());
        try {
            metricDefinitionMapper.insert(draft);
            cache.put(metricKey, draft);
            return true;
        } catch (Exception ex) {
            log.debug("register metric draft {} failed: {}", metricKey, ex.getMessage());
            return false;
        }
    }

    private String categoryOf(String metricKey) {
        int dot = metricKey.indexOf('.');
        return dot > 0 ? metricKey.substring(0, dot) : "其他";
    }
}