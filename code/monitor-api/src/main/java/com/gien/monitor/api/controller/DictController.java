package com.gien.monitor.api.controller;

import com.gien.monitor.common.api.ApiResponse;
import com.gien.monitor.dao.entity.SysDict;
import com.gien.monitor.system.dict.SysDictService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/dicts")
@RequiredArgsConstructor
public class DictController {

    private final SysDictService dictService;

    @GetMapping
    public ApiResponse<List<SysDict>> list(@RequestParam(required = false) String dictCode) {
        return ApiResponse.ok(dictService.list(dictCode));
    }

    @GetMapping("/grouped")
    public ApiResponse<Map<String, List<SysDict>>> grouped() {
        return ApiResponse.ok(dictService.grouped());
    }

    @PreAuthorize("hasAuthority('system:config')")
    @PostMapping
    public ApiResponse<SysDict> save(@RequestBody SysDict dict) {
        return ApiResponse.ok(dictService.save(dict));
    }

    @PreAuthorize("hasAuthority('system:config')")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        dictService.delete(id);
        return ApiResponse.ok();
    }
}