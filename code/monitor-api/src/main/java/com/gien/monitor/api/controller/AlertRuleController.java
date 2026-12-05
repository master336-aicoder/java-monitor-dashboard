package com.gien.monitor.api.controller;

import com.gien.monitor.alert.engine.AlertEngine;
import com.gien.monitor.alert.rule.AlertRuleService;
import com.gien.monitor.common.api.ApiResponse;
import com.gien.monitor.common.api.PageResult;
import com.gien.monitor.dao.entity.AlertRule;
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

@RestController
@RequestMapping("/api/v1/alert-rules")
@RequiredArgsConstructor
public class AlertRuleController {

    private final AlertRuleService ruleService;
    private final AlertEngine alertEngine;

    @PreAuthorize("hasAuthority('alert:view')")
    @GetMapping
    public ApiResponse<PageResult<AlertRule>> page(PageQuery query,
                                                   @RequestParam(required = false) String ruleType,
                                                   @RequestParam(required = false) String level,
                                                   @RequestParam(required = false) Integer enabled) {
        return ApiResponse.ok(ruleService.page(query, ruleType, level, enabled));
    }

    @PreAuthorize("hasAuthority('alert:view')")
    @GetMapping("/all")
    public ApiResponse<List<AlertRule>> listAll() {
        return ApiResponse.ok(ruleService.listAll());
    }

    @PreAuthorize("hasAuthority('alert:view')")
    @GetMapping("/{id}")
    public ApiResponse<AlertRule> get(@PathVariable Long id) {
        return ApiResponse.ok(ruleService.get(id));
    }

    @PreAuthorize("hasAuthority('alert:rule')")
    @PostMapping
    public ApiResponse<AlertRule> create(@RequestBody AlertRule rule) {
        AlertRule created = ruleService.create(rule);
        alertEngine.invalidateRuleCache();
        return ApiResponse.ok(created);
    }

    @PreAuthorize("hasAuthority('alert:rule')")
    @PutMapping("/{id}")
    public ApiResponse<AlertRule> update(@PathVariable Long id, @RequestBody AlertRule patch) {
        AlertRule updated = ruleService.update(id, patch);
        alertEngine.invalidateRuleCache();
        return ApiResponse.ok(updated);
    }

    @PreAuthorize("hasAuthority('alert:rule')")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        ruleService.delete(id);
        alertEngine.invalidateRuleCache();
        return ApiResponse.ok();
    }
}