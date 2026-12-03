package com.gien.monitor.metric;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gien.monitor.common.api.PageResult;
import com.gien.monitor.dao.entity.MetricDefinition;
import com.gien.monitor.dao.mapper.MetricDefinitionMapper;
import com.gien.monitor.domain.support.PageQuery;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class MetricDefinitionService {

    private final MetricDefinitionMapper metricDefinitionMapper;
    private final Map<String, MetricDefinition> cache = new ConcurrentHashMap<>();

    public PageResult<MetricDefinition> page(PageQuery query, String category, String objectType) {
        LambdaQueryWrapper<MetricDefinition> wrapper = new LambdaQueryWrapper<MetricDefinition>()
                .eq(StringUtils.hasText(category), MetricDefinition::getCategory, category)
                .eq(StringUtils.hasText(objectType), MetricDefinition::getObjectType, objectType)
                .and(StringUtils.hasText(query.getKeyword()), w -> w
                        .like(MetricDefinition::getMetricKey, query.getKeyword())
                        .or().like(MetricDefinition::getName, query.getKeyword()))
                .orderByAsc(MetricDefinition::getId);
        Page<MetricDefinition> page = metricDefinitionMapper.selectPage(
                new Page<>(query.safePage(), query.safeSize()), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize());
    }

    public List<MetricDefinition> listAll() {
        return metricDefinitionMapper.selectList(new LambdaQueryWrapper<MetricDefinition>().orderByAsc(MetricDefinition::getId));
    }

    public MetricDefinition find(String metricKey) {
        MetricDefinition cached = cache.get(metricKey);
        if (cached != null) {
            return cached;
        }
        MetricDefinition definition = metricDefinitionMapper.selectOne(
                new LambdaQueryWrapper<MetricDefinition>().eq(MetricDefinition::getMetricKey, metricKey).last("limit 1"));
        if (definition != null) {
            cache.put(metricKey, definition);
        }
        return definition;
    }

    public MetricDefinition save(MetricDefinition definition) {
        if (definition.getId() == null) {
            metricDefinitionMapper.insert(definition);
        } else {
            metricDefinitionMapper.updateById(definition);
        }
        cache.remove(definition.getMetricKey());
        return definition;
    }

    public void delete(Long id) {
        MetricDefinition definition = metricDefinitionMapper.selectById(id);
        if (definition != null) {
            metricDefinitionMapper.deleteById(id);
            cache.remove(definition.getMetricKey());
        }
    }
}