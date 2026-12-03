package com.gien.monitor.api.controller;

import com.gien.monitor.common.api.ApiResponse;
import com.gien.monitor.common.metric.MetricPoint;
import com.gien.monitor.metric.MetricIngestService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/internal/v1")
@RequiredArgsConstructor
public class InternalController {

    private final MetricIngestService metricIngestService;

    @PostMapping("/metrics")
    public ApiResponse<Map<String, Object>> push(@RequestBody List<MetricPoint> points) {
        int accepted = metricIngestService.ingest(points);
        return ApiResponse.ok(Map.of("accepted", accepted));
    }

    @GetMapping("/health")
    public ApiResponse<Map<String, Object>> health() {
        return ApiResponse.ok(Map.of("status", "UP", "time", LocalDateTime.now()));
    }
}