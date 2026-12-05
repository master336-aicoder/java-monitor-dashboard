package com.gien.monitor.api.controller;

import com.gien.monitor.common.api.ApiResponse;
import com.gien.monitor.common.api.PageResult;
import com.gien.monitor.common.metric.MetricPoint;
import com.gien.monitor.dao.entity.MetricDefinition;
import com.gien.monitor.domain.support.PageQuery;
import com.gien.monitor.metric.MetricDefinitionService;
import com.gien.monitor.metric.MetricQueryService;
import com.gien.monitor.metric.latest.LatestValueService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/metrics")
@RequiredArgsConstructor
public class MetricController {

    private final MetricQueryService metricQueryService;
    private final MetricDefinitionService metricDefinitionService;
    private final LatestValueService latestValueService;

    @PreAuthorize("hasAuthority('metric:view')")
    @GetMapping("/definitions")
    public ApiResponse<PageResult<MetricDefinition>> definitions(PageQuery query,
                                                                 @RequestParam(required = false) String category,
                                                                 @RequestParam(required = false) String objectType,
                                                                 @RequestParam(required = false) Integer enabled,
                                                                 @RequestParam(required = false) String source) {
        return ApiResponse.ok(metricDefinitionService.page(query, category, objectType, enabled, source));
    }

    @PreAuthorize("hasAuthority('metric:view')")
    @GetMapping("/definitions/all")
    public ApiResponse<List<MetricDefinition>> allDefinitions() {
        return ApiResponse.ok(metricDefinitionService.listAll());
    }

    @PreAuthorize("hasAuthority('metric:view')")
    @GetMapping("/catalog")
    public ApiResponse<List<Map<String, Object>>> catalog(
            @RequestParam(required = false) String objectType,
            @RequestParam(required = false) Integer enabled) {
        return ApiResponse.ok(metricDefinitionService.catalog(objectType, enabled));
    }

    @PreAuthorize("hasAuthority('metric:view')")
    @GetMapping("/categories")
    public ApiResponse<List<String>> categories() {
        return ApiResponse.ok(metricDefinitionService.categories());
    }

    /**
     * Collection coverage: for every metric key of one object type, whether data arrived in the last
     * 24 hours and how many objects reported it.
     */
    @PreAuthorize("hasAuthority('metric:view')")
    @GetMapping("/coverage")
    public ApiResponse<Map<String, Object>> coverage(@RequestParam(defaultValue = "HOST") String objectType,
                                                     @RequestParam(defaultValue = "24") int hours) {
        long threshold = System.currentTimeMillis() - hours * 3600_000L;
        Map<String, LatestValueService.Coverage> snapshot = latestValueService.coverage(objectType);
        List<MetricDefinition> definitions = metricDefinitionService.listAll().stream()
                .filter(definition -> objectType.equalsIgnoreCase(definition.getObjectType()))
                .toList();
        List<Map<String, Object>> rows = new ArrayList<>();
        int covered = 0;
        for (MetricDefinition definition : definitions) {
            LatestValueService.Coverage item = snapshot.get(definition.getMetricKey());
            boolean hasData = item != null && item.lastTimestamp() >= threshold;
            if (hasData) {
                covered++;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", definition.getId());
            row.put("metricKey", definition.getMetricKey());
            row.put("name", definition.getName());
            row.put("category", definition.getCategory());
            row.put("enabled", definition.getEnabled());
            row.put("source", definition.getSource());
            row.put("covered", hasData);
            row.put("lastTimestamp", item == null ? null : item.lastTimestamp());
            row.put("objectCount", item == null ? 0 : item.objectCount());
            row.put("objectIds", item == null ? List.of() : item.objectIds());
            rows.add(row);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("objectType", objectType);
        result.put("hours", hours);
        result.put("total", definitions.size());
        result.put("covered", covered);
        result.put("missing", definitions.size() - covered);
        result.put("rows", rows);
        return ApiResponse.ok(result);
    }

    @PreAuthorize("hasAuthority('metric:view')")
    @GetMapping("/definitions/{id}")
    public ApiResponse<MetricDefinition> definition(@PathVariable Long id) {
        return ApiResponse.ok(metricDefinitionService.get(id));
    }

    @PreAuthorize("hasAuthority('metric:edit')")
    @PostMapping("/definitions")
    public ApiResponse<MetricDefinition> saveDefinition(@RequestBody MetricDefinition definition) {
        return ApiResponse.ok(metricDefinitionService.save(definition));
    }

    @PreAuthorize("hasAuthority('metric:edit')")
    @PutMapping("/definitions/{id}")
    public ApiResponse<MetricDefinition> updateDefinition(@PathVariable Long id,
                                                          @RequestBody MetricDefinition definition) {
        definition.setId(id);
        return ApiResponse.ok(metricDefinitionService.save(definition));
    }

    @PreAuthorize("hasAuthority('metric:edit')")
    @PutMapping("/definitions/{id}/enabled")
    public ApiResponse<MetricDefinition> toggleDefinition(@PathVariable Long id,
                                                          @RequestParam boolean enabled) {
        return ApiResponse.ok(metricDefinitionService.setEnabled(id, enabled));
    }

    @PreAuthorize("hasAuthority('metric:edit')")
    @DeleteMapping("/definitions/{id}")
    public ApiResponse<Void> deleteDefinition(@PathVariable Long id) {
        metricDefinitionService.delete(id);
        return ApiResponse.ok();
    }

    @PreAuthorize("hasAuthority('metric:view')")
    @GetMapping("/series")
    public ApiResponse<List<MetricPoint>> series(@RequestParam String objectType,
                                                 @RequestParam String objectId,
                                                 @RequestParam String metricKey,
                                                 @RequestParam long from,
                                                 @RequestParam long to,
                                                 @RequestParam(required = false) Integer maxPoints) {
        return ApiResponse.ok(metricQueryService.series(objectType, objectId, metricKey, from, to, maxPoints));
    }

    @PreAuthorize("hasAuthority('metric:view')")
    @GetMapping("/latest")
    public ApiResponse<Map<String, Object>> latest(@RequestParam String objectType,
                                                   @RequestParam String objectId,
                                                   @RequestParam List<String> metricKeys) {
        return ApiResponse.ok(metricQueryService.latest(objectType, objectId, metricKeys));
    }

    @PreAuthorize("hasAuthority('metric:view')")
    @GetMapping("/latest-batch")
    public ApiResponse<List<MetricPoint>> latestBatch(@RequestParam String objectType,
                                                      @RequestParam String metricKey,
                                                      @RequestParam List<String> objectIds) {
        return ApiResponse.ok(metricQueryService.latestBatch(objectType, metricKey, objectIds));
    }
}