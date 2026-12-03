package com.gien.monitor.api.controller;

import com.gien.monitor.common.api.ApiResponse;
import com.gien.monitor.common.api.PageResult;
import com.gien.monitor.common.metric.MetricPoint;
import com.gien.monitor.dao.entity.MetricDefinition;
import com.gien.monitor.domain.support.PageQuery;
import com.gien.monitor.metric.MetricDefinitionService;
import com.gien.monitor.metric.MetricQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/metrics")
@RequiredArgsConstructor
public class MetricController {

    private final MetricQueryService metricQueryService;
    private final MetricDefinitionService metricDefinitionService;

    @GetMapping("/definitions")
    public ApiResponse<PageResult<MetricDefinition>> definitions(PageQuery query,
                                                                 @RequestParam(required = false) String category,
                                                                 @RequestParam(required = false) String objectType) {
        return ApiResponse.ok(metricDefinitionService.page(query, category, objectType));
    }

    @GetMapping("/definitions/all")
    public ApiResponse<List<MetricDefinition>> allDefinitions() {
        return ApiResponse.ok(metricDefinitionService.listAll());
    }

    @PostMapping("/definitions")
    public ApiResponse<MetricDefinition> saveDefinition(@RequestBody MetricDefinition definition) {
        return ApiResponse.ok(metricDefinitionService.save(definition));
    }

    @DeleteMapping("/definitions/{id}")
    public ApiResponse<Void> deleteDefinition(@PathVariable Long id) {
        metricDefinitionService.delete(id);
        return ApiResponse.ok();
    }

    @GetMapping("/series")
    public ApiResponse<List<MetricPoint>> series(@RequestParam String objectType,
                                                 @RequestParam String objectId,
                                                 @RequestParam String metricKey,
                                                 @RequestParam long from,
                                                 @RequestParam long to,
                                                 @RequestParam(required = false) Integer maxPoints) {
        return ApiResponse.ok(metricQueryService.series(objectType, objectId, metricKey, from, to, maxPoints));
    }

    @GetMapping("/latest")
    public ApiResponse<Map<String, Object>> latest(@RequestParam String objectType,
                                                   @RequestParam String objectId,
                                                   @RequestParam List<String> metricKeys) {
        return ApiResponse.ok(metricQueryService.latest(objectType, objectId, metricKeys));
    }

    @GetMapping("/latest-batch")
    public ApiResponse<List<MetricPoint>> latestBatch(@RequestParam String objectType,
                                                      @RequestParam String metricKey,
                                                      @RequestParam List<String> objectIds) {
        return ApiResponse.ok(metricQueryService.latestBatch(objectType, metricKey, objectIds));
    }
}