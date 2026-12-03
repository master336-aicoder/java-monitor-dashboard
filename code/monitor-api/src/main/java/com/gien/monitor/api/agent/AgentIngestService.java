package com.gien.monitor.api.agent;

import com.gien.monitor.common.exception.BizException;
import com.gien.monitor.common.exception.ErrorCode;
import com.gien.monitor.common.metric.MetricPoint;
import com.gien.monitor.dao.entity.AgentConfig;
import com.gien.monitor.dao.entity.AgentInfo;
import com.gien.monitor.domain.agent.AgentService;
import com.gien.monitor.domain.host.HostService;
import com.gien.monitor.metric.MetricIngestService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class AgentIngestService {

    private final AgentService agentService;
    private final HostService hostService;
    private final MetricIngestService metricIngestService;

    public AgentInfo verify(String agentId, String token) {
        if (agentId == null || agentId.isBlank()) {
            throw BizException.of(ErrorCode.A0001, "agentId is required");
        }
        AgentInfo info = agentService.getByAgentId(agentId);
        if (info == null) {
            throw BizException.of(ErrorCode.A0004, "agent not registered");
        }
        if (info.getTokenHash() != null && !info.getTokenHash().isBlank()
                && !info.getTokenHash().equals(sha256(token))) {
            throw BizException.of(ErrorCode.A0002, "agent token invalid");
        }
        return info;
    }

    public AgentInfo register(String agentId, String hostname, String ip, String version, String osType,
                              String token, String tokenHash) {
        String hash = tokenHash != null && !tokenHash.isBlank() ? tokenHash : sha256(token);
        AgentInfo info = agentService.register(agentId, hostname, ip, version, osType, hash);
        hostService.markHeartbeat(agentId, ip, "ONLINE");
        return info;
    }

    public void heartbeat(String agentId, String token, Integer queueSize, Long droppedCount) {
        verify(agentId, token);
        agentService.heartbeat(agentId, queueSize, droppedCount);
        hostService.markHeartbeat(agentId, null, "ONLINE");
    }

    public int ingest(String agentId, String token, String ip, List<MetricPoint> points) {
        verify(agentId, token);
        agentService.heartbeat(agentId, null, null);
        hostService.markHeartbeat(agentId, ip, "ONLINE");
        if (points == null || points.isEmpty()) {
            return 0;
        }
        return metricIngestService.ingest(points);
    }

    public AgentConfig config(String agentId, String token) {
        verify(agentId, token);
        return agentService.currentConfig(agentId);
    }

    public static String sha256(String value) {
        if (value == null) {
            return null;
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder builder = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                builder.append(String.format("%02x", b));
            }
            return builder.toString();
        } catch (Exception ex) {
            throw new IllegalStateException("sha256 unavailable", ex);
        }
    }
}