package com.gien.monitor.collect.plugin;

import com.gien.monitor.collect.spi.CollectContext;
import com.gien.monitor.collect.spi.CollectResult;
import com.gien.monitor.collect.spi.CollectorPlugin;
import com.gien.monitor.common.metric.MetricPoint;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Agentless Docker collection over SSH. The remote host only needs the docker CLI and permission to
 * talk to the daemon; the collected gauges are the container counts, summed CPU usage and summed
 * container memory.
 */
@Slf4j
@Component
public class DockerSshPlugin implements CollectorPlugin {

    private static final String TEST_COMMAND = "docker version --format '{{.Server.Version}}' 2>/dev/null";

    @Override
    public String code() {
        return "ssh-docker";
    }

    @Override
    public String name() {
        return "Docker SSH Collector";
    }

    @Override
    public String targetType() {
        return "DOCKER";
    }

    @Override
    public boolean testConnection(CollectContext context) {
        try (SshExec.Connection connection = SshExec.connect(context)) {
            return connection != null && !connection.exec(TEST_COMMAND, context.getTimeoutMs()).isBlank();
        } catch (Exception ex) {
            log.debug("ssh docker test connection to {} failed: {}", context.getTarget(), ex.getMessage());
            return false;
        }
    }

    @Override
    public CollectResult collect(CollectContext context) {
        long started = System.currentTimeMillis();
        try (SshExec.Connection connection = SshExec.connect(context)) {
            if (connection == null) {
                return CollectResult.fail("E4003", "ssh session could not be established", 0);
            }
            String output = connection.exec(DockerMetrics.COMMAND, context.getTimeoutMs());
            List<MetricPoint> points = parse(PluginSupport.objectId(context), output);
            return CollectResult.ok(points, System.currentTimeMillis() - started);
        } catch (Exception ex) {
            return CollectResult.fail("E4003", "docker ssh collection failed: " + ex.getMessage(),
                    System.currentTimeMillis() - started);
        }
    }

    List<MetricPoint> parse(String objectId, String output) {
        PluginSupport.Builder builder = PluginSupport.builder("HOST", objectId);
        DockerMetrics.addTo(builder, DockerMetrics.parse(List.of(output.split("\\R"))));
        return new ArrayList<>(builder.build());
    }
}