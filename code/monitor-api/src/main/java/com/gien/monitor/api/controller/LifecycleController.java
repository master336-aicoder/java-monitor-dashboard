package com.gien.monitor.api.controller;

import com.gien.monitor.common.api.ApiResponse;
import com.gien.monitor.dao.entity.LifecycleEntry;
import com.gien.monitor.dao.entity.OsVersionInfo;
import com.gien.monitor.domain.lifecycle.LifecycleService;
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
@RequestMapping("/api/v1/lifecycle")
@RequiredArgsConstructor
public class LifecycleController {

    private final LifecycleService lifecycleService;

    @PreAuthorize("hasAuthority('lifecycle:view')")
    @GetMapping("/entries")
    public ApiResponse<List<LifecycleEntry>> entries(@RequestParam(required = false) String productType) {
        return ApiResponse.ok(lifecycleService.listEntries(productType));
    }

    @PreAuthorize("hasAuthority('lifecycle:edit')")
    @PostMapping("/entries")
    public ApiResponse<LifecycleEntry> saveEntry(@RequestBody LifecycleEntry entry) {
        return ApiResponse.ok(lifecycleService.saveEntry(entry));
    }

    @PreAuthorize("hasAuthority('lifecycle:edit')")
    @DeleteMapping("/entries/{id}")
    public ApiResponse<Void> deleteEntry(@PathVariable Long id) {
        lifecycleService.deleteEntry(id);
        return ApiResponse.ok();
    }

    @PreAuthorize("hasAuthority('lifecycle:view')")
    @GetMapping("/hosts/{hostId}/os-version")
    public ApiResponse<OsVersionInfo> osVersion(@PathVariable Long hostId) {
        return ApiResponse.ok(lifecycleService.getOsVersion(hostId));
    }

    @PreAuthorize("hasAuthority('lifecycle:edit')")
    @PutMapping("/hosts/{hostId}/os-version")
    public ApiResponse<Void> saveOsVersion(@PathVariable Long hostId, @RequestBody OsVersionInfo info) {
        info.setHostId(hostId);
        lifecycleService.saveOsVersion(info);
        return ApiResponse.ok();
    }

    @PreAuthorize("hasAuthority('lifecycle:view')")
    @GetMapping("/eol-summary")
    public ApiResponse<Map<String, Object>> eolSummary() {
        return ApiResponse.ok(lifecycleService.eolSummary());
    }
}