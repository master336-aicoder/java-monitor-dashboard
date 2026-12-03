package com.gien.monitor.system.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.gien.monitor.dao.entity.SysConfig;
import com.gien.monitor.dao.mapper.SysConfigMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SysConfigService {

    private final SysConfigMapper configMapper;

    public List<SysConfig> list() {
        return configMapper.selectList(new LambdaQueryWrapper<SysConfig>().orderByAsc(SysConfig::getCfgKey));
    }

    public String get(String key, String defaultValue) {
        SysConfig config = configMapper.selectOne(new LambdaQueryWrapper<SysConfig>()
                .eq(SysConfig::getCfgKey, key).last("limit 1"));
        return config == null || config.getCfgValue() == null ? defaultValue : config.getCfgValue();
    }

    @Transactional
    public SysConfig save(SysConfig config) {
        config.setUpdatedAt(LocalDateTime.now());
        SysConfig existing = config.getId() == null
                ? configMapper.selectOne(new LambdaQueryWrapper<SysConfig>()
                        .eq(SysConfig::getCfgKey, config.getCfgKey()).last("limit 1"))
                : null;
        if (existing != null) {
            existing.setCfgValue(config.getCfgValue());
            existing.setRemark(config.getRemark());
            existing.setUpdatedAt(LocalDateTime.now());
            configMapper.updateById(existing);
            return existing;
        }
        if (config.getId() == null) {
            configMapper.insert(config);
        } else {
            configMapper.updateById(config);
        }
        return config;
    }

    @Transactional
    public void delete(Long id) {
        configMapper.deleteById(id);
    }
}