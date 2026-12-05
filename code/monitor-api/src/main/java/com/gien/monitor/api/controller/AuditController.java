package com.gien.monitor.api.controller;

import com.gien.monitor.common.api.ApiResponse;
import com.gien.monitor.common.api.PageResult;
import com.gien.monitor.dao.entity.AuditLog;
import com.gien.monitor.domain.support.PageQuery;
import com.gien.monitor.system.audit.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.prepost.PreAuthorize;

@RestController
@RequestMapping("/api/v1/audit-logs")
@RequiredArgsConstructor
public class AuditController {

    private final AuditService auditService;

    @PreAuthorize("hasAuthority('system:audit')")
    @GetMapping
    public ApiResponse<PageResult<AuditLog>> page(PageQuery query,
                                                  @RequestParam(required = false) String action) {
        return ApiResponse.ok(auditService.page(query, action));
    }
}