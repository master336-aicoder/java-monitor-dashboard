package com.gien.monitor.api.controller;

import com.gien.monitor.api.agent.AgentIngestService;
import com.gien.monitor.common.api.ApiResponse;
import com.gien.monitor.common.metric.MetricPoint;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/agent/v1")
@RequiredArgsConstructor
public class AgentController {

    private final AgentIngestService agentIngestService;

    public record RegisterRequest(String agentId, String hostname, String ip, String version, String osType,
                                  String token) {
    }

    public record HeartbeatRequest(String agentId, String token, Integer queueSize, Long droppedCount) {
    }

    public record IngestRequest(String agentId, String token, List<MetricPoint> points) {
    }

    @PostMapping("/register")
    public ApiResponse<Map<String, Object>> register(@RequestBody RegisterRequest request) {
        agentIngestService.register(request.agentId(), request.hostname(), request.ip(), request.version(),
                request.osType(), request.token(), null);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("agentId", request.agentId());
        body.put("intervalSeconds", 60);
        body.put("ack", true);
        return ApiResponse.ok(body);
    }

    @PostMapping("/heartbeat")
    public ApiResponse<Void> heartbeat(@RequestBody HeartbeatRequest request) {
        agentIngestService.heartbeat(request.agentId(), request.token(), request.queueSize(),
                request.droppedCount());
        return ApiResponse.ok();
    }

    @PostMapping("/ingest")
    public ApiResponse<Map<String, Object>> ingest(@RequestBody IngestRequest request,
                                                   HttpServletRequest servletRequest) {
        int accepted = agentIngestService.ingest(request.agentId(), request.token(),
                clientIp(servletRequest), request.points());
        return ApiResponse.ok(Map.of("accepted", accepted));
    }

    @GetMapping("/config")
    public ApiResponse<Object> config(@RequestHeader("X-Agent-Id") String agentId,
                                      @RequestHeader("X-Agent-Token") String token) {
        return ApiResponse.ok(agentIngestService.config(agentId, token));
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}