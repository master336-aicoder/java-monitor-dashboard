package com.gien.monitor.system.dict;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.gien.monitor.dao.entity.SysDict;
import com.gien.monitor.dao.mapper.SysDictMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SysDictService {

    private final SysDictMapper dictMapper;

    public List<SysDict> list(String dictCode) {
        return dictMapper.selectList(new LambdaQueryWrapper<SysDict>()
                .eq(dictCode != null && !dictCode.isBlank(), SysDict::getDictCode, dictCode)
                .orderByAsc(SysDict::getDictCode).orderByAsc(SysDict::getSortNo));
    }

    public Map<String, List<SysDict>> grouped() {
        Map<String, List<SysDict>> result = new LinkedHashMap<>();
        for (SysDict dict : list(null)) {
            result.computeIfAbsent(dict.getDictCode(), k -> new java.util.ArrayList<>()).add(dict);
        }
        return result;
    }

    @Transactional
    public SysDict save(SysDict dict) {
        if (dict.getId() == null) {
            dictMapper.insert(dict);
        } else {
            dictMapper.updateById(dict);
        }
        return dict;
    }

    @Transactional
    public void delete(Long id) {
        dictMapper.deleteById(id);
    }
}