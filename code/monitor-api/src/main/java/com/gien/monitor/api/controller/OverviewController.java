package com.gien.monitor.api.controller;

import com.gien.monitor.common.api.ApiResponse;
import com.gien.monitor.view.OverviewService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/overview")
@RequiredArgsConstructor
public class OverviewController {

    private final OverviewService overviewService;

    @PreAuthorize("hasAuthority('overview:view')")
    @GetMapping
    public ApiResponse<Map<String, Object>> overview() {
        return ApiResponse.ok(overviewService.overview());
    }
}