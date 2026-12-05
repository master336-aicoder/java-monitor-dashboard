package com.gien.monitor.api.controller;

import com.gien.monitor.common.api.ApiResponse;
import com.gien.monitor.common.api.PageResult;
import com.gien.monitor.dao.entity.Cluster;
import com.gien.monitor.dao.entity.Component;
import com.gien.monitor.domain.asset.ComponentService;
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
@RequestMapping("/api/v1/components")
@RequiredArgsConstructor
public class ComponentController {

    private final ComponentService componentService;

    @PreAuthorize("hasAuthority('component:view')")
    @GetMapping
    public ApiResponse<PageResult<Component>> page(PageQuery query,
                                                   @RequestParam(required = false) String compType,
                                                   @RequestParam(required = false) String status,
                                                   @RequestParam(required = false) String bizSystem) {
        return ApiResponse.ok(componentService.page(query, compType, status, bizSystem));
    }

    @PreAuthorize("hasAuthority('component:view')")
    @GetMapping("/all")
    public ApiResponse<List<Component>> listAll() {
        return ApiResponse.ok(componentService.listAll());
    }

    @PreAuthorize("hasAuthority('component:view')")
    @GetMapping("/stats")
    public ApiResponse<Map<String, Object>> stats() {
        return ApiResponse.ok(componentService.stats());
    }

    @PreAuthorize("hasAuthority('component:view')")
    @GetMapping("/{id}")
    public ApiResponse<Component> get(@PathVariable Long id) {
        return ApiResponse.ok(componentService.get(id));
    }

    @PreAuthorize("hasAuthority('component:edit')")
    @PostMapping
    public ApiResponse<Component> create(@RequestBody Component component) {
        return ApiResponse.ok(componentService.create(component));
    }

    @PreAuthorize("hasAuthority('component:edit')")
    @PutMapping("/{id}")
    public ApiResponse<Component> update(@PathVariable Long id, @RequestBody Component patch) {
        return ApiResponse.ok(componentService.update(id, patch));
    }

    @PreAuthorize("hasAuthority('component:edit')")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        componentService.delete(id);
        return ApiResponse.ok();
    }

    @PreAuthorize("hasAuthority('component:view')")
    @GetMapping("/clusters")
    public ApiResponse<List<Cluster>> clusters() {
        return ApiResponse.ok(componentService.listClusters());
    }

    @PreAuthorize("hasAuthority('component:edit')")
    @PostMapping("/clusters")
    public ApiResponse<Cluster> createCluster(@RequestBody Cluster cluster) {
        return ApiResponse.ok(componentService.createCluster(cluster));
    }

    @PreAuthorize("hasAuthority('component:edit')")
    @DeleteMapping("/clusters/{id}")
    public ApiResponse<Void> deleteCluster(@PathVariable Long id) {
        componentService.deleteCluster(id);
        return ApiResponse.ok();
    }
}