package com.gien.monitor.domain.agent;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.gien.monitor.common.exception.BizException;
import com.gien.monitor.common.exception.ErrorCode;
import com.gien.monitor.dao.entity.AgentConfig;
import com.gien.monitor.dao.entity.AgentInfo;
import com.gien.monitor.dao.mapper.AgentConfigMapper;
import com.gien.monitor.dao.mapper.AgentInfoMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AgentService {

    private final AgentInfoMapper agentInfoMapper;
    private final AgentConfigMapper agentConfigMapper;

    public List<AgentInfo> listAll() {
        return agentInfoMapper.selectList(new LambdaQueryWrapper<AgentInfo>().orderByAsc(AgentInfo::getHostname));
    }

    public AgentInfo getByAgentId(String agentId) {
        return agentInfoMapper.selectOne(new LambdaQueryWrapper<AgentInfo>()
                .eq(AgentInfo::getAgentId, agentId).last("limit 1"));
    }

    @Transactional
    public AgentInfo register(String agentId, String hostname, String ip, String version, String osType, String tokenHash) {
        AgentInfo agent = getByAgentId(agentId);
        if (agent == null) {
            agent = new AgentInfo();
            agent.setAgentId(agentId);
            agent.setHostname(hostname);
            agent.setIp(ip);
            agent.setVersion(version);
            agent.setOsType(osType);
            agent.setStatus("ONLINE");
            agent.setTokenHash(tokenHash);
            agent.setConfigVersion(1);
            agent.setQueueSize(0);
            agent.setDroppedCount(0L);
            agent.setRegisteredAt(LocalDateTime.now());
            agent.setLastHeartbeatAt(LocalDateTime.now());
            agentInfoMapper.insert(agent);
        } else {
            agent.setHostname(hostname);
            agent.setIp(ip);
            agent.setVersion(version);
            agent.setOsType(osType);
            agent.setStatus("ONLINE");
            agent.setLastHeartbeatAt(LocalDateTime.now());
            agentInfoMapper.updateById(agent);
        }
        return agent;
    }

    @Transactional
    public void heartbeat(String agentId, Integer queueSize, Long droppedCount) {
        AgentInfo agent = getByAgentId(agentId);
        if (agent == null) {
            throw BizException.of(ErrorCode.A0004, "agent not registered: " + agentId);
        }
        agent.setStatus("ONLINE");
        agent.setLastHeartbeatAt(LocalDateTime.now());
        agent.setQueueSize(queueSize);
        if (droppedCount != null) {
            agent.setDroppedCount(droppedCount);
        }
        agentInfoMapper.updateById(agent);
    }

    public AgentConfig currentConfig(String agentId) {
        return agentConfigMapper.selectOne(new LambdaQueryWrapper<AgentConfig>()
                .eq(AgentConfig::getAgentId, agentId).orderByDesc(AgentConfig::getConfigVersion).last("limit 1"));
    }

    @Transactional
    public AgentConfig publishConfig(String agentId, String content) {
        AgentConfig last = currentConfig(agentId);
        AgentConfig config = new AgentConfig();
        config.setAgentId(agentId);
        config.setConfigVersion(last == null ? 1 : last.getConfigVersion() + 1);
        config.setContent(content);
        config.setUpdatedAt(LocalDateTime.now());
        agentConfigMapper.insert(config);
        return config;
    }

    public long onlineCount() {
        return agentInfoMapper.selectCount(new LambdaQueryWrapper<AgentInfo>().eq(AgentInfo::getStatus, "ONLINE"));
    }
}
