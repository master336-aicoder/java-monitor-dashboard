package com.gien.monitor.api.controller;

import com.gien.monitor.api.dto.AuthDtos;
import com.gien.monitor.common.api.ApiResponse;
import com.gien.monitor.common.api.PageResult;
import com.gien.monitor.dao.entity.Host;
import com.gien.monitor.dao.entity.HostGroup;
import com.gien.monitor.dao.entity.HostTag;
import com.gien.monitor.domain.host.HostService;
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
@RequestMapping("/api/v1/hosts")
@RequiredArgsConstructor
public class HostController {

    private final HostService hostService;

    @PreAuthorize("hasAuthority('host:view')")
    @GetMapping
    public ApiResponse<PageResult<Host>> page(PageQuery query,
                                             @RequestParam(required = false) String osType,
                                             @RequestParam(required = false) String status,
                                             @RequestParam(required = false) String bizSystem,
                                             @RequestParam(required = false) String env) {
        return ApiResponse.ok(hostService.page(query, osType, status, bizSystem, env));
    }

    @PreAuthorize("hasAuthority('host:view')")
    @GetMapping("/all")
    public ApiResponse<List<Host>> listAll() {
        return ApiResponse.ok(hostService.listAll());
    }

    @PreAuthorize("hasAuthority('host:view')")
    @GetMapping("/stats")
    public ApiResponse<Map<String, Object>> stats() {
        return ApiResponse.ok(hostService.stats());
    }

    @PreAuthorize("hasAuthority('host:view')")
    @GetMapping("/{id}")
    public ApiResponse<Host> get(@PathVariable Long id) {
        return ApiResponse.ok(hostService.get(id));
    }

    @PreAuthorize("hasAuthority('host:edit')")
    @PostMapping
    public ApiResponse<Host> create(@RequestBody Host host) {
        return ApiResponse.ok(hostService.create(host));
    }

    @PreAuthorize("hasAuthority('host:edit')")
    @PutMapping("/{id}")
    public ApiResponse<Host> update(@PathVariable Long id, @RequestBody Host patch) {
        return ApiResponse.ok(hostService.update(id, patch));
    }

    @PreAuthorize("hasAuthority('host:edit')")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        hostService.delete(id);
        return ApiResponse.ok();
    }

    @PreAuthorize("hasAuthority('host:view')")
    @GetMapping("/groups")
    public ApiResponse<List<HostGroup>> groups() {
        return ApiResponse.ok(hostService.listGroups());
    }

    @PreAuthorize("hasAuthority('host:edit')")
    @PostMapping("/groups")
    public ApiResponse<HostGroup> createGroup(@RequestBody HostGroup group) {
        return ApiResponse.ok(hostService.createGroup(group));
    }

    @PreAuthorize("hasAuthority('host:edit')")
    @DeleteMapping("/groups/{id}")
    public ApiResponse<Void> deleteGroup(@PathVariable Long id) {
        hostService.deleteGroup(id);
        return ApiResponse.ok();
    }

    @PreAuthorize("hasAuthority('host:edit')")
    @PostMapping("/groups/{id}/hosts")
    public ApiResponse<Void> assignGroup(@PathVariable Long id, @RequestBody AuthDtos.IdsRequest request) {
        hostService.assignGroup(id, request.ids());
        return ApiResponse.ok();
    }

    @PreAuthorize("hasAuthority('host:view')")
    @GetMapping("/groups/{id}/hosts")
    public ApiResponse<List<Long>> groupHosts(@PathVariable Long id) {
        return ApiResponse.ok(hostService.listGroupHostIds(id));
    }

    @PreAuthorize("hasAuthority('host:view')")
    @GetMapping("/{id}/tags")
    public ApiResponse<List<HostTag>> tags(@PathVariable Long id) {
        return ApiResponse.ok(hostService.listTags(id));
    }

    @PreAuthorize("hasAuthority('host:edit')")
    @PutMapping("/{id}/tags")
    public ApiResponse<Void> replaceTags(@PathVariable Long id, @RequestBody List<HostTag> tags) {
        hostService.replaceTags(id, tags);
        return ApiResponse.ok();
    }
}