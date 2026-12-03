package com.gien.monitor.bootstrap;

import com.alibaba.nacos.api.NacosFactory;
import com.alibaba.nacos.api.naming.NamingService;
import com.alibaba.nacos.api.naming.pojo.Instance;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.util.Properties;

/**
 * Optional Nacos service registration. Disabled by default because the
 * development environment has no Nacos server; enable with
 * monitor.nacos.enabled=true and provide the server address.
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "monitor.nacos", name = "enabled", havingValue = "true")
public class NacosRegistrar {

    @Value("${monitor.nacos.server-addr:127.0.0.1:8848}")
    private String serverAddr;

    @Value("${monitor.nacos.namespace:}")
    private String namespace;

    @Value("${monitor.nacos.group:DEFAULT_GROUP}")
    private String group;

    @Value("${monitor.nacos.service-name:monitor-platform}")
    private String serviceName;

    @Value("${server.port:18080}")
    private int port;

    private NamingService namingService;

    @PostConstruct
    public void register() {
        try {
            Properties properties = new Properties();
            properties.put("serverAddr", serverAddr);
            if (namespace != null && !namespace.isBlank()) {
                properties.put("namespace", namespace);
            }
            namingService = NacosFactory.createNamingService(properties);
            Instance instance = new Instance();
            instance.setIp(java.net.InetAddress.getLocalHost().getHostAddress());
            instance.setPort(port);
            instance.setServiceName(serviceName);
            instance.setHealthy(true);
            namingService.registerInstance(serviceName, group, instance);
            log.info("registered to nacos: {}:{} group={}", instance.getIp(), port, group);
        } catch (Exception ex) {
            log.warn("nacos registration skipped: {}", ex.getMessage());
        }
    }

    @PreDestroy
    public void deregister() {
        if (namingService == null) {
            return;
        }
        try {
            namingService.shutDown();
        } catch (Exception ex) {
            log.debug("nacos shutdown failed: {}", ex.getMessage());
        }
    }
}