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
 * Agentless Linux collection over SSH. A single remote script returns the load, memory, disk, OS,
 * TCP, file descriptor, process, disk IO and (optionally) docker facts that are then mapped onto
 * metric keys.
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
            "echo '###os'; cat /etc/os-release 2>/dev/null | head -n 4",
            // TCP state histogram: field 4 of /proc/net/tcp{,6} is the hex state code.
            "echo '###tcp'; cat /proc/net/tcp /proc/net/tcp6 2>/dev/null"
                    + " | awk 'FNR>1 {print $4}' | sort | uniq -c",
            // Allocated file handles (first column of file-nr).
            "echo '###fd'; cat /proc/sys/fs/file-nr 2>/dev/null | awk '{print $1}'",
            "echo '###procs'; ls -d /proc/[0-9]* 2>/dev/null | wc -l",
            // Sector counters of physical block devices: column 6 = read, column 10 = written.
            // Partitions (sda1, nvme0n1p1) are excluded so their counters are not double counted.
            "echo '###diskio'; cat /proc/diskstats 2>/dev/null"
                    + " | awk '$3 ~ /^(sd[a-z]+|hd[a-z]+|vd[a-z]+|xvd[a-z]+|nvme[0-9]+n[0-9]+|mmcblk[0-9]+)$/"
                    + " {r+=$6; w+=$10} END {print r+0, w+0}'",
            // Inode usage of the root filesystem: column 2 = total inodes, column 3 = used.
            "echo '###inode'; df -P -i -k / 2>/dev/null | sed -n '2p'",
            // Optional section: absent docker CLI or missing permission simply yields no output.
            "echo '###docker'; " + DockerMetrics.COMMAND);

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
        try (SshExec.Connection connection = SshExec.connect(context)) {
            return connection != null && !connection.exec("echo ok", context.getTimeoutMs()).isBlank();
        } catch (Exception ex) {
            log.debug("ssh test connection to {} failed: {}", context.getTarget(), ex.getMessage());
            return false;
        }
    }

    @Override
    public CollectResult collect(CollectContext context) {
        long started = System.currentTimeMillis();
        try (SshExec.Connection connection = SshExec.connect(context)) {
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
        List<String> dockerLines = new ArrayList<>();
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
                        // "available" is the last column of "free -m"; absent on very old releases.
                        if (parts.length >= 7) {
                            builder.add("mem.available_mb", PluginSupport.parseDouble(parts[6]));
                        }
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
                case "tcp" -> {
                    // "<count> <hex state>" as produced by "sort | uniq -c".
                    String[] parts = line.split("\\s+");
                    if (parts.length >= 2) {
                        Double count = PluginSupport.parseDouble(parts[0]);
                        switch (parts[1].toUpperCase()) {
                            case "01" -> builder.add("tcp.established", count);
                            case "0A" -> builder.add("tcp.listen", count);
                            case "06" -> builder.add("tcp.time_wait", count);
                            default -> {
                            }
                        }
                    }
                }
                case "fd" -> builder.add("os.fd_used", PluginSupport.parseDouble(line));
                case "inode" -> {
                    String[] parts = line.split("\\s+");
                    if (parts.length >= 3) {
                        Double inodes = PluginSupport.parseDouble(parts[1]);
                        Double usedInodes = PluginSupport.parseDouble(parts[2]);
                        if (inodes != null && usedInodes != null && inodes > 0) {
                            builder.add("disk.inode_usage_pct", usedInodes / inodes * 100.0);
                        }
                    }
                }
                case "procs" -> builder.add("process.count", PluginSupport.parseDouble(line));
                case "diskio" -> {
                    // Raw 512-byte sector counters: read sectors then written sectors.
                    String[] parts = line.split("\\s+");
                    if (parts.length >= 2) {
                        Double readSectors = PluginSupport.parseDouble(parts[0]);
                        Double writeSectors = PluginSupport.parseDouble(parts[1]);
                        builder.add("disk.io_read_kb", readSectors == null ? null : readSectors * 512.0 / 1024.0);
                        builder.add("disk.io_write_kb", writeSectors == null ? null : writeSectors * 512.0 / 1024.0);
                    }
                }
                case "docker" -> dockerLines.add(line);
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
        // Docker is optional: without a CLI/daemon the section stays empty and no docker.* is emitted.
        DockerMetrics.addTo(builder, DockerMetrics.parse(dockerLines));
        List<MetricPoint> points = new ArrayList<>(builder.build());
        return points;
    }
}