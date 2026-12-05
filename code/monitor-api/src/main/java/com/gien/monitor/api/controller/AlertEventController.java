package com.gien.monitor.api.controller;

import com.gien.monitor.alert.event.AlertEventService;
import com.gien.monitor.alert.event.AlertSilenceService;
import com.gien.monitor.alert.event.AssigneeDirectory;
import com.gien.monitor.api.security.CurrentUser;
import com.gien.monitor.api.sse.AlertStreamService;
import com.gien.monitor.common.api.ApiResponse;
import com.gien.monitor.common.api.PageResult;
import com.gien.monitor.dao.entity.AlertEvent;
import com.gien.monitor.dao.entity.AlertEventAction;
import com.gien.monitor.dao.entity.AlertSilence;
import com.gien.monitor.domain.support.PageQuery;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/alerts")
@RequiredArgsConstructor
public class AlertEventController {

    private final AlertEventService eventService;
    private final AlertSilenceService silenceService;
    private final AssigneeDirectory assigneeDirectory;
    private final AlertStreamService streamService;

    @PreAuthorize("hasAuthority('alert:view')")
    @GetMapping
    public ApiResponse<PageResult<AlertEvent>> page(PageQuery query,
                                                    @RequestParam(required = false) String status,
                                                    @RequestParam(required = false) String level,
                                                    @RequestParam(required = false) String objectType,
                                                    @RequestParam(required = false) String assignee,
                                                    @RequestParam(required = false) Boolean unacknowledged) {
        return ApiResponse.ok(eventService.page(query, status, level, objectType, assignee, unacknowledged));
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

    /** Event, timeline and delivery log in one payload, used by the detail drawer. */
    @PreAuthorize("hasAuthority('alert:view')")
    @GetMapping("/{id}/detail")
    public ApiResponse<Map<String, Object>> detail(@PathVariable Long id) {
        return ApiResponse.ok(eventService.detail(id));
    }

    @PreAuthorize("hasAuthority('alert:view')")
    @GetMapping("/{id}/timeline")
    public ApiResponse<List<AlertEventAction>> timeline(@PathVariable Long id) {
        return ApiResponse.ok(eventService.timeline(id));
    }

    @PreAuthorize("hasAuthority('alert:edit')")
    @PostMapping("/{id}/ack")
    public ApiResponse<AlertEvent> ack(@PathVariable Long id,
                                       @RequestBody(required = false) Map<String, String> body) {
        String note = body == null ? null : body.get("note");
        return ApiResponse.ok(eventService.ack(id, CurrentUser.username(), note));
    }

    @PreAuthorize("hasAuthority('alert:edit')")
    @PostMapping("/{id}/assign")
    public ApiResponse<AlertEvent> assign(@PathVariable Long id,
                                          @RequestBody Map<String, Object> body) {
        Long assigneeId = body.get("assigneeId") == null ? null : Long.valueOf(body.get("assigneeId").toString());
        String assigneeName = body.get("assigneeName") == null ? null : body.get("assigneeName").toString();
        return ApiResponse.ok(eventService.assign(id, assigneeId, assigneeName, CurrentUser.username()));
    }

    @PreAuthorize("hasAuthority('alert:edit')")
    @PostMapping("/{id}/comments")
    public ApiResponse<AlertEvent> comment(@PathVariable Long id,
                                           @RequestBody Map<String, String> body) {
        String content = body == null ? null : body.get("content");
        return ApiResponse.ok(eventService.comment(id, content, CurrentUser.username()));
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

    /** Operator picker for the assign action. */
    @PreAuthorize("hasAuthority('alert:view')")
    @GetMapping("/assignees")
    public ApiResponse<List<Map<String, Object>>> assignees() {
        return ApiResponse.ok(assigneeDirectory.list());
    }

    // ------------------------------------------------------------------ silences

    @PreAuthorize("hasAuthority('alert:view')")
    @GetMapping("/silences")
    public ApiResponse<List<AlertSilence>> silences() {
        return ApiResponse.ok(silenceService.list());
    }

    @PreAuthorize("hasAuthority('alert:rule')")
    @PostMapping("/silences")
    public ApiResponse<AlertSilence> createSilence(@RequestBody AlertSilence silence) {
        silence.setId(null);
        return ApiResponse.ok(silenceService.save(silence, CurrentUser.username()));
    }

    @PreAuthorize("hasAuthority('alert:rule')")
    @PutMapping("/silences/{id}")
    public ApiResponse<AlertSilence> updateSilence(@PathVariable Long id,
                                                   @RequestBody AlertSilence silence) {
        silence.setId(id);
        return ApiResponse.ok(silenceService.save(silence, CurrentUser.username()));
    }

    @PreAuthorize("hasAuthority('alert:rule')")
    @DeleteMapping("/silences/{id}")
    public ApiResponse<Void> deleteSilence(@PathVariable Long id) {
        silenceService.delete(id);
        return ApiResponse.ok(null);
    }
}