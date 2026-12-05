package com.gien.monitor.api.controller;

import com.gien.monitor.collect.spi.CollectContext;
import com.gien.monitor.collect.spi.CollectParamResolver;
import com.gien.monitor.collect.spi.CollectScheduler;
import com.gien.monitor.collect.spi.CollectorPlugin;
import com.gien.monitor.collect.spi.PluginRegistry;
import com.gien.monitor.common.api.ApiResponse;
import com.gien.monitor.common.api.PageResult;
import com.gien.monitor.dao.entity.CollectRun;
import com.gien.monitor.dao.entity.CollectRunLog;
import com.gien.monitor.dao.entity.CollectTask;
import com.gien.monitor.domain.collect.CollectTaskService;
import com.gien.monitor.domain.support.PageQuery;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/collect-tasks")
@RequiredArgsConstructor
public class CollectTaskController {

    private final CollectTaskService taskService;
    private final CollectScheduler collectScheduler;
    private final PluginRegistry pluginRegistry;
    private final CollectParamResolver paramResolver;

    @PreAuthorize("hasAuthority('collect:view')")
    @GetMapping
    public ApiResponse<PageResult<CollectTask>> page(PageQuery query,
                                                     @RequestParam(required = false) String pluginCode,
                                                     @RequestParam(required = false) Integer enabled) {
        return ApiResponse.ok(taskService.page(query, pluginCode, enabled));
    }

    @PreAuthorize("hasAuthority('collect:view')")
    @GetMapping("/{id}")
    public ApiResponse<CollectTask> get(@PathVariable Long id) {
        return ApiResponse.ok(taskService.get(id));
    }

    @PreAuthorize("hasAuthority('collect:edit')")
    @PostMapping
    public ApiResponse<CollectTask> create(@RequestBody CollectTask task) {
        CollectTask created = taskService.create(task);
        collectScheduler.reload(created.getId());
        return ApiResponse.ok(created);
    }

    @PreAuthorize("hasAuthority('collect:edit')")
    @PutMapping("/{id}")
    public ApiResponse<CollectTask> update(@PathVariable Long id, @RequestBody CollectTask patch) {
        CollectTask updated = taskService.update(id, patch);
        collectScheduler.reload(id);
        return ApiResponse.ok(updated);
    }

    @PreAuthorize("hasAuthority('collect:edit')")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        collectScheduler.cancel(id);
        taskService.delete(id);
        return ApiResponse.ok();
    }

    @PreAuthorize("hasAuthority('collect:edit')")
    @PostMapping("/{id}/run")
    public ApiResponse<Map<String, Object>> run(@PathVariable Long id) {
        return ApiResponse.ok(collectScheduler.run(id));
    }

    @PreAuthorize("hasAuthority('collect:view')")
    @GetMapping("/{id}/runs")
    public ApiResponse<PageResult<CollectRun>> runs(@PathVariable Long id, PageQuery query) {
        return ApiResponse.ok(taskService.runs(id, query));
    }

    @PreAuthorize("hasAuthority('collect:view')")
    @GetMapping("/runs/{runId}/logs")
    public ApiResponse<List<CollectRunLog>> runLogs(@PathVariable String runId) {
        return ApiResponse.ok(taskService.runLogs(runId));
    }

    @PreAuthorize("hasAuthority('collect:view')")
    @GetMapping("/plugins")
    public ApiResponse<List<Map<String, String>>> plugins() {
        return ApiResponse.ok(pluginRegistry.describe());
    }

    @PreAuthorize("hasAuthority('collect:edit')")
    @PostMapping("/test-connection")
    public ApiResponse<Map<String, Object>> testConnection(@RequestBody CollectTask task) {
        CollectorPlugin plugin = pluginRegistry.require(task.getPluginCode());
        String target = task.getTargetExpr() == null ? "" : task.getTargetExpr().split("[,;\\s]+")[0];
        Map<String, String> params = paramResolver.resolve(task.getParams());
        CollectContext context = CollectContext.builder()
                .targetType(task.getTargetType())
                .target(target)
                .port(paramResolver.port(params))
                .timeoutMs(task.getTimeoutMs() == null ? 5000 : task.getTimeoutMs())
                .params(params)
                .build();
        boolean ok = plugin.testConnection(context);
        return ApiResponse.ok(Map.of("plugin", plugin.code(), "target", target, "success", ok));
    }

    @PreAuthorize("hasAuthority('collect:edit')")
    @PostMapping("/reload")
    public ApiResponse<Void> reload() {
        collectScheduler.reload();
        return ApiResponse.ok();
    }
}