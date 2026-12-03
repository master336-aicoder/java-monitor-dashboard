package com.gien.monitor.api.controller;

import com.gien.monitor.common.api.ApiResponse;
import com.gien.monitor.dao.entity.Dashboard;
import com.gien.monitor.view.DashboardService;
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
@RequestMapping("/api/v1/dashboards")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping
    public ApiResponse<List<Dashboard>> list() {
        return ApiResponse.ok(dashboardService.list());
    }

    @GetMapping("/{id}")
    public ApiResponse<Dashboard> get(@PathVariable Long id) {
        return ApiResponse.ok(dashboardService.get(id));
    }

    @GetMapping("/{id}/render")
    public ApiResponse<Map<String, Object>> render(@PathVariable Long id,
                                                   @RequestParam(required = false) Long from,
                                                   @RequestParam(required = false) Long to) {
        return ApiResponse.ok(dashboardService.render(id, from, to));
    }

    @PostMapping
    public ApiResponse<Dashboard> save(@RequestBody Dashboard dashboard) {
        return ApiResponse.ok(dashboardService.save(dashboard));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        dashboardService.delete(id);
        return ApiResponse.ok();
    }
}