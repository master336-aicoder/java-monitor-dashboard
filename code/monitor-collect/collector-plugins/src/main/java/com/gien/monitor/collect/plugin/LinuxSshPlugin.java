package com.gien.monitor.collect.plugin;

import com.gien.monitor.collect.spi.CollectContext;
import com.gien.monitor.collect.spi.CollectResult;
import com.gien.monitor.collect.spi.CollectorPlugin;
import com.gien.monitor.common.metric.MetricPoint;
import com.jcraft.jsch.ChannelExec;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.Session;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Agentless Linux collection over SSH. A single remote script returns the load, memory, disk and
 * OS facts that are then mapped onto metric keys.
 */
@Slf4j
@Component
public class LinuxSshPlugin implements CollectorPlugin {

    private static final String SCRIPT = String.join("; ",
            "echo '###load'; cat /proc/loadavg 2>/dev/null",
            "echo '###cores'; nproc 2>/dev/null || grep -c processor /proc/cpuinfo",
            "echo '###mem'; free -m 2>/dev/null | sed -n '2p'",
            "echo '###disk'; df -P -k / 2>/dev/null | sed -n '2p'",
            "echo '###uptime'; cut -d. -f1 /proc/uptime 2>/dev/null",
            "echo '###os'; cat /etc/os-release 2>/dev/null | head -n 4");

    @Override
    public String code() {
        return "ssh-linux";
    }

    @Override
    public String name() {
        return "Linux SSH Collector";
    }

    @Override
    public String targetType() {
        return "LINUX";
    }

    @Override
    public boolean testConnection(CollectContext context) {
        try (SshConnection connection = connect(context)) {
            return connection != null && !connection.exec("echo ok", context.getTimeoutMs()).isBlank();
        } catch (Exception ex) {
            log.debug("ssh test connection to {} failed: {}", context.getTarget(), ex.getMessage());
            return false;
        }
    }

    @Override
    public CollectResult collect(CollectContext context) {
        long started = System.currentTimeMillis();
        try (SshConnection connection = connect(context)) {
            if (connection == null) {
                return CollectResult.fail("E4001", "ssh session could not be established", 0);
            }
            String output = connection.exec(SCRIPT, context.getTimeoutMs());
            List<MetricPoint> points = parse(PluginSupport.objectId(context), output);
            return CollectResult.ok(points, System.currentTimeMillis() - started);
        } catch (Exception ex) {
            return CollectResult.fail("E4002", "ssh collection failed: " + ex.getMessage(),
                    System.currentTimeMillis() - started);
        }
    }

    List<MetricPoint> parse(String target, String output) {
        PluginSupport.Builder builder = PluginSupport.builder("HOST", target);
        Double load1 = null;
        Double cores = null;
        String section = "";
        for (String rawLine : output.split("\\R")) {
            String line = rawLine.trim();
            if (line.startsWith("###")) {
                section = line.substring(3);
                continue;
            }
            if (line.isEmpty()) {
                continue;
            }
            switch (section) {
                case "load" -> {
                    String[] parts = line.split("\\s+");
                    if (parts.length >= 3) {
                        load1 = PluginSupport.parseDouble(parts[0]);
                        builder.add("cpu.load1", load1);
                        builder.add("cpu.load5", PluginSupport.parseDouble(parts[1]));
                        builder.add("cpu.load15", PluginSupport.parseDouble(parts[2]));
                    }
                }
                case "cores" -> {
                    cores = PluginSupport.parseDouble(line);
                    builder.add("cpu.cores", cores);
                }
                case "mem" -> {
                    String[] parts = line.split("\\s+");
                    if (parts.length >= 3) {
                        Double total = PluginSupport.parseDouble(parts[1]);
                        Double used = PluginSupport.parseDouble(parts[2]);
                        builder.add("mem.total_mb", total);
                        builder.add("mem.used_mb", used);
                        if (total != null && used != null && total > 0) {
                            builder.add("mem.usage_pct", used / total * 100.0);
                        }
                    }
                }
                case "disk" -> {
                    String[] parts = line.split("\\s+");
                    if (parts.length >= 3) {
                        Double totalKb = PluginSupport.parseDouble(parts[1]);
                        Double usedKb = PluginSupport.parseDouble(parts[2]);
                        builder.add("disk.total_gb", totalKb == null ? null : totalKb / 1024 / 1024);
                        builder.add("disk.used_gb", usedKb == null ? null : usedKb / 1024 / 1024);
                        if (totalKb != null && usedKb != null && totalKb > 0) {
                            builder.add("disk.usage_pct", usedKb / totalKb * 100.0);
                        }
                    }
                }
                case "uptime" -> builder.add("os.uptime_sec", PluginSupport.parseDouble(line));
                case "os" -> {
                    int idx = line.indexOf('=');
                    if (idx > 0) {
                        String key = line.substring(0, idx).trim();
                        String value = line.substring(idx + 1).replace("\"", "").trim();
                        if ("VERSION_ID".equals(key)) {
                            builder.addText("os.version_major", value.split("\\.")[0]);
                        }
                    }
                }
                default -> {
                }
            }
        }
        // Load average normalised by core count is the closest agentless equivalent of cpu.usage.
        if (load1 != null && cores != null && cores > 0) {
            builder.add("cpu.usage", Math.min(100.0, load1 / cores * 100.0));
        }
        List<MetricPoint> points = new ArrayList<>(builder.build());
        return points;
    }

    private SshConnection connect(CollectContext context) throws Exception {
        String user = context.secret("username");
        String password = context.secret("password");
        int port = context.getPort() == null ? 22 : context.getPort();
        if (user == null) {
            return null;
        }
        JSch jsch = new JSch();
        Session session = jsch.getSession(user, context.getTarget(), port);
        session.setPassword(password == null ? "" : password);
        session.setConfig("StrictHostKeyChecking", "no");
        session.setTimeout(context.getTimeoutMs() == null ? 5000 : context.getTimeoutMs());
        session.connect();
        return new SshConnection(session);
    }

    private static final class SshConnection implements AutoCloseable {

        private final Session session;

        SshConnection(Session session) {
            this.session = session;
        }

        String exec(String command, Integer timeoutMs) throws Exception {
            ChannelExec channel = (ChannelExec) session.openChannel("exec");
            channel.setCommand(command);
            ByteArrayOutputStream error = new ByteArrayOutputStream();
            channel.setErrStream(error);
            InputStream in = channel.getInputStream();
            channel.connect(timeoutMs == null ? 5000 : timeoutMs);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            long deadline = System.currentTimeMillis() + (timeoutMs == null ? 5000 : timeoutMs);
            while (true) {
                while (in.available() > 0) {
                    int read = in.read(buffer);
                    if (read < 0) {
                        break;
                    }
                    out.write(buffer, 0, read);
                }
                if (channel.isClosed()) {
                    if (in.available() > 0) {
                        continue;
                    }
                    break;
                }
                if (System.currentTimeMillis() > deadline) {
                    throw new IllegalStateException("ssh command timeout");
                }
                Thread.sleep(50);
            }
            channel.disconnect();
            String stderr = error.toString(StandardCharsets.UTF_8);
            if (!stderr.isBlank()) {
                log.debug("ssh stderr: {}", stderr.trim());
            }
            return out.toString(StandardCharsets.UTF_8);
        }

        @Override
        public void close() {
            if (session != null && session.isConnected()) {
                session.disconnect();
            }
        }
    }
}