package com.gien.monitor.domain.host;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gien.monitor.common.api.PageResult;
import com.gien.monitor.common.exception.BizException;
import com.gien.monitor.common.exception.ErrorCode;
import com.gien.monitor.dao.entity.Host;
import com.gien.monitor.dao.entity.HostGroup;
import com.gien.monitor.dao.entity.HostGroupMember;
import com.gien.monitor.dao.entity.HostTag;
import com.gien.monitor.dao.mapper.HostGroupMapper;
import com.gien.monitor.dao.mapper.HostGroupMemberMapper;
import com.gien.monitor.dao.mapper.HostMapper;
import com.gien.monitor.dao.mapper.HostTagMapper;
import com.gien.monitor.domain.support.PageQuery;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class HostService {

    private final HostMapper hostMapper;
    private final HostGroupMapper hostGroupMapper;
    private final HostGroupMemberMapper hostGroupMemberMapper;
    private final HostTagMapper hostTagMapper;

    public PageResult<Host> page(PageQuery query, String osType, String status, String bizSystem, String env) {
        LambdaQueryWrapper<Host> wrapper = new LambdaQueryWrapper<Host>()
                .eq(Host::getDeleted, 0)
                .eq(StringUtils.hasText(osType), Host::getOsType, osType)
                .eq(StringUtils.hasText(status), Host::getStatus, status)
                .eq(StringUtils.hasText(bizSystem), Host::getBizSystem, bizSystem)
                .eq(StringUtils.hasText(env), Host::getEnv, env)
                .and(StringUtils.hasText(query.getKeyword()), w -> w
                        .like(Host::getHostname, query.getKeyword())
                        .or().like(Host::getIp, query.getKeyword())
                        .or().like(Host::getOwner, query.getKeyword()))
                .orderByDesc(Host::getId);
        Page<Host> page = hostMapper.selectPage(new Page<>(query.safePage(), query.safeSize()), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize());
    }

    public List<Host> listAll() {
        return hostMapper.selectList(new LambdaQueryWrapper<Host>().eq(Host::getDeleted, 0).orderByAsc(Host::getHostname));
    }

    public List<Host> listByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return hostMapper.selectBatchIds(ids);
    }

    public Host get(Long id) {
        Host host = hostMapper.selectById(id);
        if (host == null || (host.getDeleted() != null && host.getDeleted() == 1)) {
            throw BizException.of(ErrorCode.A1001);
        }
        return host;
    }

    public Host getByIp(String ip) {
        return hostMapper.selectOne(new LambdaQueryWrapper<Host>().eq(Host::getIp, ip).eq(Host::getDeleted, 0).last("limit 1"));
    }

    public Host getByAgentId(String agentId) {
        return hostMapper.selectOne(new LambdaQueryWrapper<Host>().eq(Host::getAgentId, agentId).eq(Host::getDeleted, 0).last("limit 1"));
    }

    @Transactional
    public Host create(Host host) {
        if (host.getIp() == null || host.getIp().isBlank()) {
            throw BizException.of(ErrorCode.A0001, "ip is required");
        }
        Host exists = getByIp(host.getIp());
        if (exists != null) {
            throw BizException.of(ErrorCode.A1002, "host with ip " + host.getIp() + " already exists");
        }
        host.setId(null);
        host.setDeleted(0);
        if (host.getStatus() == null) {
            host.setStatus("UNKNOWN");
        }
        if (host.getCollectMode() == null) {
            host.setCollectMode("AGENTLESS");
        }
        if (host.getImportance() == null) {
            host.setImportance("C");
        }
        host.setCreatedAt(LocalDateTime.now());
        host.setUpdatedAt(LocalDateTime.now());
        hostMapper.insert(host);
        return host;
    }

    @Transactional
    public Host update(Long id, Host patch) {
        Host host = get(id);
        if (patch.getIp() != null && !patch.getIp().equals(host.getIp())) {
            Host other = getByIp(patch.getIp());
            if (other != null && !other.getId().equals(id)) {
                throw BizException.of(ErrorCode.A1002);
            }
        }
        patch.setId(id);
        patch.setDeleted(null);
        patch.setCreatedAt(null);
        patch.setUpdatedAt(LocalDateTime.now());
        hostMapper.updateById(patch);
        return get(id);
    }

    @Transactional
    public void delete(Long id) {
        Host host = get(id);
        host.setDeleted(1);
        host.setUpdatedAt(LocalDateTime.now());
        hostMapper.updateById(host);
    }

    public void markHeartbeat(String agentId, String ip, String status) {
        Host host = getByAgentId(agentId);
        if (host == null && ip != null) {
            host = getByIp(ip);
        }
        if (host == null) {
            return;
        }
        host.setStatus(status == null ? "ONLINE" : status);
        host.setLastHeartbeatAt(LocalDateTime.now());
        host.setUpdatedAt(LocalDateTime.now());
        if (host.getAgentId() == null) {
            host.setAgentId(agentId);
        }
        hostMapper.updateById(host);
    }

    public Map<String, Object> stats() {
        List<Host> hosts = listAll();
        Map<String, Long> byStatus = new LinkedHashMap<>();
        Map<String, Long> byOsType = new LinkedHashMap<>();
        Map<String, Long> byEnv = new LinkedHashMap<>();
        for (Host h : hosts) {
            byStatus.merge(nullTo(h.getStatus(), "UNKNOWN"), 1L, Long::sum);
            byOsType.merge(nullTo(h.getOsType(), "UNKNOWN"), 1L, Long::sum);
            byEnv.merge(nullTo(h.getEnv(), "UNKNOWN"), 1L, Long::sum);
        }
        Map<String, Object> result = new HashMap<>();
        result.put("total", hosts.size());
        result.put("online", byStatus.getOrDefault("ONLINE", 0L));
        result.put("offline", byStatus.getOrDefault("OFFLINE", 0L));
        result.put("unknown", hosts.size() - byStatus.getOrDefault("ONLINE", 0L) - byStatus.getOrDefault("OFFLINE", 0L));
        result.put("byStatus", byStatus);
        result.put("byOsType", byOsType);
        result.put("byEnv", byEnv);
        return result;
    }

    private String nullTo(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    public List<HostGroup> listGroups() {
        return hostGroupMapper.selectList(new LambdaQueryWrapper<HostGroup>().orderByAsc(HostGroup::getId));
    }

    @Transactional
    public HostGroup createGroup(HostGroup group) {
        group.setId(null);
        group.setCreatedAt(LocalDateTime.now());
        hostGroupMapper.insert(group);
        return group;
    }

    @Transactional
    public void deleteGroup(Long groupId) {
        hostGroupMapper.deleteById(groupId);
        hostGroupMemberMapper.delete(new LambdaQueryWrapper<HostGroupMember>().eq(HostGroupMember::getGroupId, groupId));
    }

    @Transactional
    public void assignGroup(Long groupId, List<Long> hostIds) {
        hostGroupMemberMapper.delete(new LambdaQueryWrapper<HostGroupMember>().eq(HostGroupMember::getGroupId, groupId));
        if (hostIds == null) {
            return;
        }
        for (Long hostId : hostIds) {
            HostGroupMember member = new HostGroupMember();
            member.setGroupId(groupId);
            member.setHostId(hostId);
            hostGroupMemberMapper.insert(member);
        }
    }

    public List<Long> listGroupHostIds(Long groupId) {
        List<HostGroupMember> members = hostGroupMemberMapper.selectList(
                new LambdaQueryWrapper<HostGroupMember>().eq(HostGroupMember::getGroupId, groupId));
        List<Long> ids = new ArrayList<>();
        for (HostGroupMember m : members) {
            ids.add(m.getHostId());
        }
        return ids;
    }

    @Transactional
    public void replaceTags(Long hostId, List<HostTag> tags) {
        get(hostId);
        hostTagMapper.delete(new LambdaQueryWrapper<HostTag>().eq(HostTag::getHostId, hostId));
        if (tags == null) {
            return;
        }
        for (HostTag tag : tags) {
            tag.setId(null);
            tag.setHostId(hostId);
            hostTagMapper.insert(tag);
        }
    }

    public List<HostTag> listTags(Long hostId) {
        return hostTagMapper.selectList(new LambdaQueryWrapper<HostTag>().eq(HostTag::getHostId, hostId));
    }
}
