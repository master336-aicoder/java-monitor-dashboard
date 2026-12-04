package com.gien.monitor.report;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gien.monitor.common.api.PageResult;
import com.gien.monitor.common.exception.BizException;
import com.gien.monitor.common.exception.ErrorCode;
import com.gien.monitor.dao.entity.ReportTask;
import com.gien.monitor.dao.entity.ReportTemplate;
import com.gien.monitor.dao.mapper.ReportTaskMapper;
import com.gien.monitor.domain.support.PageQuery;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReportTaskService {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final ReportTaskMapper taskMapper;
    private final ReportTemplateService templateService;
    private final ReportDataProvider dataProvider;
    private final ReportExportService exportService;

    @Value("${monitor.report.output-dir:./data/reports}")
    private String outputDir;

    public PageResult<ReportTask> page(PageQuery query, String status) {
        LambdaQueryWrapper<ReportTask> wrapper = new LambdaQueryWrapper<ReportTask>()
                .eq(status != null && !status.isBlank(), ReportTask::getStatus, status)
                .like(query.getKeyword() != null && !query.getKeyword().isBlank(), ReportTask::getName, query.getKeyword())
                .orderByDesc(ReportTask::getId);
        Page<ReportTask> page = taskMapper.selectPage(new Page<>(query.safePage(), query.safeSize()), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize());
    }

    public ReportTask get(Long id) {
        ReportTask task = taskMapper.selectById(id);
        if (task == null) {
            throw BizException.of(ErrorCode.A0004, "report task not found");
        }
        return task;
    }

    @Transactional
    public ReportTask create(ReportTask task) {
        task.setId(null);
        task.setStatus("PENDING");
        task.setCreatedAt(LocalDateTime.now());
        task.setDownloadToken(UUID.randomUUID().toString().replace("-", ""));
        task.setExpireAt(LocalDateTime.now().plusDays(7));
        taskMapper.insert(task);
        return task;
    }

    @Async("reportExecutor")
    public void generateAsync(Long taskId) {
        try {
            generate(taskId);
        } catch (Exception ex) {
            log.error("generate report task {} failed", taskId, ex);
            ReportTask task = taskMapper.selectById(taskId);
            if (task != null) {
                task.setStatus("FAILED");
                task.setFinishedAt(LocalDateTime.now());
                taskMapper.updateById(task);
            }
        }
    }

    public ReportTask generate(Long taskId) {
        ReportTask task = get(taskId);
        String dataset = "HOST";
        if (task.getTemplateId() != null) {
            ReportTemplate template = templateService.get(task.getTemplateId());
            if (template != null && template.getType() != null) {
                dataset = template.getType();
            }
        }
        ReportDataProvider.ReportTable table = dataProvider.build(dataset);
        String format = datasetFormat(task.getParams());
        Path dir = Paths.get(outputDir);
        try {
            Files.createDirectories(dir);
            String filename = "report-" + dataset.toLowerCase() + "-" + LocalDateTime.now().format(STAMP)
                    + ("CSV".equals(format) ? ".csv" : ".xlsx");
            Path file = dir.resolve(filename);
            try (OutputStream out = Files.newOutputStream(file)) {
                if ("CSV".equals(format)) {
                    exportService.writeCsv(table, out);
                } else {
                    exportService.writeExcel(table, out);
                }
            }
            task.setStatus("SUCCESS");
            task.setFilePath(file.toAbsolutePath().toString());
            task.setFileSize(Files.size(file));
            task.setFinishedAt(LocalDateTime.now());
            taskMapper.updateById(task);
            return task;
        } catch (Exception ex) {
            task.setStatus("FAILED");
            task.setFinishedAt(LocalDateTime.now());
            taskMapper.updateById(task);
            throw BizException.of(ErrorCode.A5005, "report generation failed: " + ex.getMessage());
        }
    }

    private String datasetFormat(String params) {
        if (params != null && params.toUpperCase().contains("CSV")) {
            return "CSV";
        }
        return "XLSX";
    }

    @Transactional
    public void delete(Long id) {
        ReportTask task = get(id);
        if (task.getFilePath() != null) {
            try {
                Files.deleteIfExists(Paths.get(task.getFilePath()));
            } catch (Exception ex) {
                log.warn("delete report file {} failed: {}", task.getFilePath(), ex.getMessage());
            }
        }
        taskMapper.deleteById(id);
    }
}