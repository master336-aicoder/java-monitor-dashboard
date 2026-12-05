package com.gien.monitor.api.controller;

import com.gien.monitor.alert.notify.InboxService;
import com.gien.monitor.api.security.CurrentUser;
import com.gien.monitor.common.api.ApiResponse;
import com.gien.monitor.common.api.PageResult;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * In-app notification inbox: unread counter, paged list, mark read.
 */
@RestController
@RequestMapping("/api/v1/inbox")
@RequiredArgsConstructor
public class InboxController {

    private final InboxService inboxService;

    @PreAuthorize("hasAuthority('alert:view')")
    @GetMapping
    public ApiResponse<PageResult<InboxService.InboxItem>> page(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Boolean unreadOnly) {
        return ApiResponse.ok(inboxService.page(CurrentUser.require().userId(), page, size, unreadOnly));
    }

    @PreAuthorize("hasAuthority('alert:view')")
    @GetMapping("/unread-count")
    public ApiResponse<Map<String, Object>> unreadCount() {
        return ApiResponse.ok(Map.of("unread", inboxService.unreadCount(CurrentUser.require().userId())));
    }

    @PreAuthorize("hasAuthority('alert:view')")
    @PostMapping("/{id}/read")
    public ApiResponse<Void> read(@PathVariable Long id) {
        inboxService.markRead(CurrentUser.require().userId(), id);
        return ApiResponse.ok(null);
    }

    @PreAuthorize("hasAuthority('alert:view')")
    @PostMapping("/read-all")
    public ApiResponse<Map<String, Object>> readAll() {
        return ApiResponse.ok(Map.of("updated", inboxService.markAllRead(CurrentUser.require().userId())));
    }
}