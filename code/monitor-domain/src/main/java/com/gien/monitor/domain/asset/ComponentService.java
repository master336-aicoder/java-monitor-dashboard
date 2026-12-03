package com.gien.monitor.domain.asset;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gien.monitor.common.api.PageResult;
import com.gien.monitor.common.exception.BizException;
import com.gien.monitor.common.exception.ErrorCode;
import com.gien.monitor.dao.entity.Cluster;
import com.gien.monitor.dao.entity.Component;
import com.gien.monitor.dao.mapper.ClusterMapper;
import com.gien.monitor.dao.mapper.ComponentMapper;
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
public class ComponentService {

    private final ComponentMapper componentMapper;
    private final ClusterMapper clusterMapper;

    public PageResult<Component> page(PageQuery query, String compType, String status, String bizSystem) {
        LambdaQueryWrapper<Component> wrapper = new LambdaQueryWrapper<Component>()
                .eq(StringUtils.hasText(compType), Component::getCompType, compType)
                .eq(StringUtils.hasText(status), Component::getStatus, status)
                .eq(StringUtils.hasText(bizSystem), Component::getBizSystem, bizSystem)
                .and(StringUtils.hasText(query.getKeyword()), w -> w
                        .like(Component::getName, query.getKeyword())
                        .or().like(Component::getVersion, query.getKeyword()))
                .orderByDesc(Component::getId);
        Page<Component> page = componentMapper.selectPage(new Page<>(query.safePage(), query.safeSize()), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize());
    }

    public List<Component> listAll() {
        return componentMapper.selectList(new LambdaQueryWrapper<Component>().orderByAsc(Component::getCompType));
    }

    public Component get(Long id) {
        Component component = componentMapper.selectById(id);
        if (component == null) {
            throw BizException.of(ErrorCode.A0004, "component not found");
        }
        return component;
    }

    @Transactional
    public Component create(Component component) {
        component.setId(null);
        component.setCreatedAt(LocalDateTime.now());
        component.setUpdatedAt(LocalDateTime.now());
        if (component.getStatus() == null) {
            component.setStatus("UNKNOWN");
        }
        componentMapper.insert(component);
        return component;
    }

    @Transactional
    public Component update(Long id, Component patch) {
        get(id);
        patch.setId(id);
        patch.setCreatedAt(null);
        patch.setUpdatedAt(LocalDateTime.now());
        componentMapper.updateById(patch);
        return get(id);
    }

    @Transactional
    public void delete(Long id) {
        get(id);
        componentMapper.deleteById(id);
    }

    public Map<String, Object> stats() {
        List<Component> all = listAll();
        Map<String, Long> byType = new LinkedHashMap<>();
        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (Component c : all) {
            byType.merge(c.getCompType() == null ? "UNKNOWN" : c.getCompType(), 1L, Long::sum);
            byStatus.merge(c.getStatus() == null ? "UNKNOWN" : c.getStatus(), 1L, Long::sum);
        }
        Map<String, Object> result = new HashMap<>();
        result.put("total", all.size());
        result.put("running", byStatus.getOrDefault("RUNNING", 0L));
        result.put("abnormal", byStatus.getOrDefault("ABNORMAL", 0L));
        result.put("stopped", byStatus.getOrDefault("STOPPED", 0L));
        result.put("byType", byType);
        result.put("byStatus", byStatus);
        return result;
    }

    public List<Cluster> listClusters() {
        return clusterMapper.selectList(new LambdaQueryWrapper<Cluster>().orderByAsc(Cluster::getId));
    }

    @Transactional
    public Cluster createCluster(Cluster cluster) {
        cluster.setId(null);
        cluster.setCreatedAt(LocalDateTime.now());
        clusterMapper.insert(cluster);
        return cluster;
    }

    @Transactional
    public void deleteCluster(Long id) {
        clusterMapper.deleteById(id);
    }
}
