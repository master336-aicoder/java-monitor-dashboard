package com.gien.monitor.api.controller;

import com.gien.monitor.common.api.ApiResponse;
import com.gien.monitor.common.api.PageResult;
import com.gien.monitor.common.exception.BizException;
import com.gien.monitor.common.exception.ErrorCode;
import com.gien.monitor.dao.entity.ReportSubscription;
import com.gien.monitor.dao.entity.ReportTask;
import com.gien.monitor.dao.entity.ReportTemplate;
import com.gien.monitor.domain.support.PageQuery;
import com.gien.monitor.report.ReportSubscriptionService;
import com.gien.monitor.report.ReportTaskService;
import com.gien.monitor.report.ReportTemplateService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.prepost.PreAuthorize;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

@RestController
@RequestMapping("/api/v1/reports")
@RequiredArgsConstructor
public class ReportController {

    private final ReportTemplateService templateService;
    private final ReportTaskService taskService;
    private final ReportSubscriptionService subscriptionService;

    @PreAuthorize("hasAuthority('report:view')")
    @GetMapping("/templates")
    public ApiResponse<List<ReportTemplate>> templates() {
        return ApiResponse.ok(templateService.list());
    }

    @PreAuthorize("hasAuthority('report:edit')")
    @PostMapping("/templates")
    public ApiResponse<ReportTemplate> saveTemplate(@RequestBody ReportTemplate template) {
        return ApiResponse.ok(templateService.save(template));
    }

    @PreAuthorize("hasAuthority('report:edit')")
    @DeleteMapping("/templates/{id}")
    public ApiResponse<Void> deleteTemplate(@PathVariable Long id) {
        templateService.delete(id);
        return ApiResponse.ok();
    }

    @PreAuthorize("hasAuthority('report:view')")
    @GetMapping("/tasks")
    public ApiResponse<PageResult<ReportTask>> tasks(PageQuery query,
                                                     @RequestParam(required = false) String status) {
        return ApiResponse.ok(taskService.page(query, status));
    }

    @PreAuthorize("hasAuthority('report:view')")
    @GetMapping("/tasks/{id}")
    public ApiResponse<ReportTask> task(@PathVariable Long id) {
        return ApiResponse.ok(taskService.get(id));
    }

    @PreAuthorize("hasAuthority('report:edit')")
    @PostMapping("/tasks")
    public ApiResponse<ReportTask> createTask(@RequestBody ReportTask task) {
        ReportTask created = taskService.create(task);
        taskService.generateAsync(created.getId());
        return ApiResponse.ok(created);
    }

    @PreAuthorize("hasAuthority('report:edit')")
    @PostMapping("/tasks/{id}/generate")
    public ApiResponse<ReportTask> generate(@PathVariable Long id) {
        return ApiResponse.ok(taskService.generate(id));
    }

    @PreAuthorize("hasAuthority('report:edit')")
    @DeleteMapping("/tasks/{id}")
    public ApiResponse<Void> deleteTask(@PathVariable Long id) {
        taskService.delete(id);
        return ApiResponse.ok();
    }

    @PreAuthorize("hasAuthority('report:view')")
    @GetMapping("/tasks/{id}/download")
    public ResponseEntity<Resource> download(@PathVariable Long id) throws java.io.IOException {
        ReportTask task = taskService.get(id);
        if (task == null || task.getFilePath() == null) {
            throw BizException.of(ErrorCode.A0004, "report file not generated yet");
        }
        Path path = Paths.get(task.getFilePath());
        if (!Files.exists(path)) {
            throw BizException.of(ErrorCode.A0004, "report file missing on disk");
        }
        String fileName = path.getFileName().toString();
        MediaType mediaType = fileName.endsWith(".csv")
                ? MediaType.parseMediaType("text/csv;charset=UTF-8")
                : MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fileName + "\"")
                .body(new FileSystemResource(path));
    }

    @PreAuthorize("hasAuthority('report:view')")
    @GetMapping("/subscriptions")
    public ApiResponse<List<ReportSubscription>> subscriptions() {
        return ApiResponse.ok(subscriptionService.list());
    }

    @PreAuthorize("hasAuthority('report:edit')")
    @PostMapping("/subscriptions")
    public ApiResponse<ReportSubscription> saveSubscription(@RequestBody ReportSubscription subscription) {
        return ApiResponse.ok(subscriptionService.save(subscription));
    }

    @PreAuthorize("hasAuthority('report:edit')")
    @DeleteMapping("/subscriptions/{id}")
    public ApiResponse<Void> deleteSubscription(@PathVariable Long id) {
        subscriptionService.delete(id);
        return ApiResponse.ok();
    }
}