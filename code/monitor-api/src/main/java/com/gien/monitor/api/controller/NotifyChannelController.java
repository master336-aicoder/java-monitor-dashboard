package com.gien.monitor.api.controller;

import com.gien.monitor.alert.notify.NotifyChannelService;
import com.gien.monitor.common.api.ApiResponse;
import com.gien.monitor.dao.entity.NotifyChannel;
import com.gien.monitor.dao.entity.NotifyPolicy;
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
@RequestMapping("/api/v1/notify")
@RequiredArgsConstructor
public class NotifyChannelController {

    private final NotifyChannelService notifyChannelService;

    @PreAuthorize("hasAuthority('notify:view')")
    @GetMapping("/channels")
    public ApiResponse<List<NotifyChannel>> channels() {
        return ApiResponse.ok(notifyChannelService.listChannels());
    }

    @PreAuthorize("hasAuthority('notify:edit')")
    @PostMapping("/channels")
    public ApiResponse<NotifyChannel> saveChannel(@RequestBody NotifyChannel channel) {
        return ApiResponse.ok(notifyChannelService.saveChannel(channel));
    }

    @PreAuthorize("hasAuthority('notify:edit')")
    @DeleteMapping("/channels/{id}")
    public ApiResponse<Void> deleteChannel(@PathVariable Long id) {
        notifyChannelService.deleteChannel(id);
        return ApiResponse.ok();
    }

    @PreAuthorize("hasAuthority('notify:view')")
    @GetMapping("/policies")
    public ApiResponse<List<NotifyPolicy>> policies() {
        return ApiResponse.ok(notifyChannelService.listPolicies());
    }

    @PreAuthorize("hasAuthority('notify:edit')")
    @PostMapping("/policies")
    public ApiResponse<NotifyPolicy> savePolicy(@RequestBody NotifyPolicy policy) {
        return ApiResponse.ok(notifyChannelService.savePolicy(policy));
    }

    @PreAuthorize("hasAuthority('notify:edit')")
    @DeleteMapping("/policies/{id}")
    public ApiResponse<Void> deletePolicy(@PathVariable Long id) {
        notifyChannelService.deletePolicy(id);
        return ApiResponse.ok();
    }
}