package com.gien.monitor.api.controller;

import com.gien.monitor.alert.event.AlertEventService;
import com.gien.monitor.api.security.CurrentUser;
import com.gien.monitor.api.sse.AlertStreamService;
import com.gien.monitor.common.api.ApiResponse;
import com.gien.monitor.common.api.PageResult;
import com.gien.monitor.dao.entity.AlertEvent;
import com.gien.monitor.domain.support.PageQuery;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/alerts")
@RequiredArgsConstructor
public class AlertEventController {

    private final AlertEventService eventService;
    private final AlertStreamService streamService;

    @PreAuthorize("hasAuthority('alert:view')")
    @GetMapping
    public ApiResponse<PageResult<AlertEvent>> page(PageQuery query,
                                                    @RequestParam(required = false) String status,
                                                    @RequestParam(required = false) String level,
                                                    @RequestParam(required = false) String objectType) {
        return ApiResponse.ok(eventService.page(query, status, level, objectType));
    }

    @PreAuthorize("hasAuthority('alert:view')")
    @GetMapping("/active")
    public ApiResponse<List<AlertEvent>> active() {
        return ApiResponse.ok(eventService.listActive());
    }

    @PreAuthorize("hasAuthority('alert:view')")
    @GetMapping("/stats")
    public ApiResponse<Map<String, Object>> stats() {
        return ApiResponse.ok(eventService.stats());
    }

    @PreAuthorize("hasAuthority('alert:view')")
    @GetMapping("/{id}")
    public ApiResponse<AlertEvent> get(@PathVariable Long id) {
        return ApiResponse.ok(eventService.get(id));
    }

    @PreAuthorize("hasAuthority('alert:edit')")
    @PostMapping("/{id}/ack")
    public ApiResponse<AlertEvent> ack(@PathVariable Long id) {
        return ApiResponse.ok(eventService.ack(id, CurrentUser.username()));
    }

    @PreAuthorize("hasAuthority('alert:edit')")
    @PostMapping("/{id}/close")
    public ApiResponse<AlertEvent> close(@PathVariable Long id,
                                         @RequestBody(required = false) Map<String, String> body) {
        String note = body == null ? null : body.get("note");
        return ApiResponse.ok(eventService.close(id, CurrentUser.username(), note));
    }

    @PreAuthorize("hasAuthority('alert:view')")
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream() {
        return streamService.subscribe();
    }
}