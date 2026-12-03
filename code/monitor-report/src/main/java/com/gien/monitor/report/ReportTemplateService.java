package com.gien.monitor.report;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.gien.monitor.common.exception.BizException;
import com.gien.monitor.common.exception.ErrorCode;
import com.gien.monitor.dao.entity.ReportTemplate;
import com.gien.monitor.dao.mapper.ReportTemplateMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ReportTemplateService {

    private final ReportTemplateMapper templateMapper;

    public List<ReportTemplate> list() {
        return templateMapper.selectList(new LambdaQueryWrapper<ReportTemplate>().orderByAsc(ReportTemplate::getId));
    }

    public ReportTemplate get(Long id) {
        ReportTemplate template = templateMapper.selectById(id);
        if (template == null) {
            throw BizException.of(ErrorCode.A0004, "report template not found");
        }
        return template;
    }

    @Transactional
    public ReportTemplate save(ReportTemplate template) {
        if (template.getId() == null) {
            templateMapper.insert(template);
        } else {
            templateMapper.updateById(template);
        }
        return template;
    }

    @Transactional
    public void delete(Long id) {
        templateMapper.deleteById(id);
    }
}