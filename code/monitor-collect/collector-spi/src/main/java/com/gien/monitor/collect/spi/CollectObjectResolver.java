package com.gien.monitor.collect.spi;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.gien.monitor.dao.entity.Component;
import com.gien.monitor.dao.entity.Host;
import com.gien.monitor.dao.mapper.ComponentMapper;
import com.gien.monitor.dao.mapper.HostMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/**
 * Resolves the platform entity a collection task points at.
 *
 * <p>A task addresses its target the way an operator thinks about it (IP address, hostname),
 * while metric storage is keyed by entity id. Resolving the id once per target keeps every
 * plugin and every query on the same series.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CollectObjectResolver {

    private final HostMapper hostMapper;
    private final ComponentMapper componentMapper;

    /**
     * @param targetType task target type, e.g. {@code LINUX}, {@code MYSQL}, {@code HOST}
     * @param target     IP address or hostname written on the task
     * @param port       port written on the task, may be {@code null}
     * @return the entity id as string, or {@code null} when the target is not registered yet
     */
    public String resolve(String targetType, String target, Integer port) {
        if (target == null || target.isBlank()) {
            return null;
        }
        String address = target.trim();
        List<Host> hosts = hostMapper.selectList(new LambdaQueryWrapper<Host>()
                .eq(Host::getDeleted, 0)
                .and(wrapper -> wrapper.eq(Host::getIp, address)
                        .or().eq(Host::getHostname, address)
                        .or().eq(Host::getAgentId, address)));
        if (hosts.isEmpty()) {
            return resolveByPort(port);
        }
        if (isHostTarget(targetType)) {
            return hosts.size() == 1 ? String.valueOf(hosts.get(0).getId()) : null;
        }
        for (Host host : hosts) {
            List<Component> components = componentMapper.selectList(new LambdaQueryWrapper<Component>()
                    .eq(Component::getHostId, host.getId()));
            Component matched = match(components, port, targetType);
            if (matched != null) {
                return String.valueOf(matched.getId());
            }
        }
        return hosts.size() == 1 ? String.valueOf(hosts.get(0).getId()) : null;
    }

    /**
     * Records the outcome of one collection attempt on the entity the task points at, so the
     * inventory pages show when an object was last reached and whether it answered.
     *
     * @param objectId resolved entity id, may be {@code null}
     * @param reachable whether the plugin reached the target
     */
    public void touch(String objectId, boolean reachable) {
        if (objectId == null || objectId.isBlank()) {
            return;
        }
        long id;
        try {
            id = Long.parseLong(objectId.trim());
        } catch (NumberFormatException e) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        Component component = componentMapper.selectById(id);
        if (component != null) {
            Component update = new Component();
            update.setId(component.getId());
            update.setLastCheckAt(now);
            update.setStatus(reachable ? "RUNNING" : "ABNORMAL");
            componentMapper.updateById(update);
            return;
        }
        Host host = hostMapper.selectById(id);
        if (host != null) {
            Host update = new Host();
            update.setId(host.getId());
            update.setLastHeartbeatAt(now);
            update.setStatus(reachable ? "ONLINE" : "OFFLINE");
            hostMapper.updateById(update);
        }
    }

    /**
     * Fallback for targets that are not a registered host address, typically a loopback address
     * used to check a local middleware instance: a globally unique port identifies the component.
     */
    private String resolveByPort(Integer port) {
        if (port == null) {
            return null;
        }
        List<Component> components = componentMapper.selectList(new LambdaQueryWrapper<Component>()
                .eq(Component::getPort, port));
        return components.size() == 1 ? String.valueOf(components.get(0).getId()) : null;
    }

    private Component match(List<Component> components, Integer port, String targetType) {
        if (port != null) {
            for (Component component : components) {
                if (port.equals(component.getPort())) {
                    return component;
                }
            }
        }
        if (targetType != null) {
            String expected = targetType.trim().toUpperCase(Locale.ROOT);
            Component found = null;
            int count = 0;
            for (Component component : components) {
                if (expected.equalsIgnoreCase(component.getCompType())) {
                    found = component;
                    count++;
                }
            }
            if (count == 1) {
                return found;
            }
        }
        return components.size() == 1 ? components.get(0) : null;
    }

    private boolean isHostTarget(String targetType) {
        if (targetType == null) {
            return false;
        }
        String value = targetType.trim().toUpperCase(Locale.ROOT);
        return "HOST".equals(value) || "LINUX".equals(value) || "WINDOWS".equals(value)
                || "AIX".equals(value) || "SOLARIS".equals(value) || "DOCKER".equals(value);
    }
}