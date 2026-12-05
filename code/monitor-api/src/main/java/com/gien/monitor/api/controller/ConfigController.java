package com.gien.monitor.api.controller;

import com.gien.monitor.common.api.ApiResponse;
import com.gien.monitor.dao.entity.SysConfig;
import com.gien.monitor.system.config.SysConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.List;

@RestController
@RequestMapping("/api/v1/configs")
@RequiredArgsConstructor
public class ConfigController {

    private final SysConfigService configService;

    @PreAuthorize("hasAuthority('system:config')")
    @GetMapping
    public ApiResponse<List<SysConfig>> list() {
        return ApiResponse.ok(configService.list());
    }

    @PreAuthorize("hasAuthority('system:config')")
    @PostMapping
    public ApiResponse<SysConfig> save(@RequestBody SysConfig config) {
        return ApiResponse.ok(configService.save(config));
    }

    @PreAuthorize("hasAuthority('system:config')")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        configService.delete(id);
        return ApiResponse.ok();
    }
}