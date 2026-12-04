package com.gien.monitor.collect.plugin;

import com.gien.monitor.collect.spi.CollectContext;
import com.gien.monitor.collect.spi.CollectResult;
import com.gien.monitor.collect.spi.CollectorPlugin;
import com.gien.monitor.common.metric.MetricPoint;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.management.MBeanServerConnection;
import javax.management.ObjectName;
import javax.management.openmbean.CompositeData;
import javax.management.remote.JMXConnector;
import javax.management.remote.JMXConnectorFactory;
import javax.management.remote.JMXServiceURL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * JMX collector for JVM based middleware (Tomcat, Kafka, ActiveMQ...). Reads the standard memory
 * and threading MBeans plus the optional application MBean declared on the task.
 */
@Slf4j
@Component
public class JmxPlugin implements CollectorPlugin {

    @Override
    public String code() {
        return "jmx";
    }

    @Override
    public String name() {
        return "JMX Collector";
    }

    @Override
    public String targetType() {
        return "JMX";
    }

    @Override
    public boolean testConnection(CollectContext context) {
        try (JmxConnection connection = connect(context)) {
            return connection != null && connection.connection.getMBeanServerConnection().getMBeanCount() > 0;
        } catch (Exception ex) {
            return false;
        }
    }

    @Override
    public CollectResult collect(CollectContext context) {
        long started = System.currentTimeMillis();
        try (JmxConnection connection = connect(context)) {
            if (connection == null) {
                return CollectResult.fail("E4501", "jmx connection could not be established", 0);
            }
            MBeanServerConnection server = connection.connection.getMBeanServerConnection();
            PluginSupport.Builder builder = PluginSupport.builder("COMPONENT", PluginSupport.objectId(context));
            CompositeData heap = (CompositeData) server.getAttribute(new ObjectName("java.lang:type=Memory"), "HeapMemoryUsage");
            CompositeData nonHeap = (CompositeData) server.getAttribute(new ObjectName("java.lang:type=Memory"), "NonHeapMemoryUsage");
            if (heap != null) {
                builder.add("jvm.heap_used_mb", ((Number) heap.get("used")).doubleValue() / 1024 / 1024);
                builder.add("jvm.heap_max_mb", ((Number) heap.get("max")).doubleValue() / 1024 / 1024);
            }
            if (nonHeap != null) {
                builder.add("jvm.nonheap_used_mb", ((Number) nonHeap.get("used")).doubleValue() / 1024 / 1024);
            }
            builder.add("jvm.thread_count",
                    ((Number) server.getAttribute(new ObjectName("java.lang:type=Threading"), "ThreadCount")).doubleValue());
            builder.add("jvm.class_count",
                    ((Number) server.getAttribute(new ObjectName("java.lang:type=ClassLoading"), "LoadedClassCount")).doubleValue());
            builder.add("jvm.uptime_ms",
                    ((Number) server.getAttribute(new ObjectName("java.lang:type=Runtime"), "Uptime")).doubleValue());
            String extra = context.param("mbeans", null);
            if (extra != null && !extra.isBlank()) {
                for (String spec : extra.split(",")) {
                    String[] parts = spec.split("#");
                    if (parts.length != 3) {
                        continue;
                    }
                    Object value = server.getAttribute(new ObjectName(parts[0]), parts[1]);
                    if (value instanceof Number number) {
                        builder.add(parts[2], number.doubleValue());
                    }
                }
            }
            List<MetricPoint> points = new ArrayList<>(builder.build());
            return CollectResult.ok(points, System.currentTimeMillis() - started);
        } catch (Exception ex) {
            return CollectResult.fail("E4502", "jmx collection failed: " + ex.getMessage(),
                    System.currentTimeMillis() - started);
        }
    }

    private JmxConnection connect(CollectContext context) throws Exception {
        String url = context.param("url", null);
        if (url == null) {
            int port = context.getPort() == null ? 9010 : context.getPort();
            url = "service:jmx:rmi:///jndi/rmi://" + context.getTarget() + ":" + port + "/jmxrmi";
        }
        Map<String, Object> env = new HashMap<>();
        String user = context.secret("username");
        String password = context.secret("password");
        if (user != null) {
            env.put(JMXConnector.CREDENTIALS, new String[]{user, password == null ? "" : password});
        }
        JMXConnector connector = JMXConnectorFactory.connect(new JMXServiceURL(url), env);
        return new JmxConnection(connector);
    }

    private static final class JmxConnection implements AutoCloseable {

        private final JMXConnector connection;

        JmxConnection(JMXConnector connection) {
            this.connection = connection;
        }

        @Override
        public void close() throws Exception {
            connection.close();
        }
    }
}