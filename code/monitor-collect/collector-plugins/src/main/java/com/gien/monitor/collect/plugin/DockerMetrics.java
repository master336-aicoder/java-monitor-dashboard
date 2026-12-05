package com.gien.monitor.collect.plugin;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Docker metrics shared by {@link LinuxSshPlugin} (optional script section) and
 * {@link DockerSshPlugin}: the remote shell snippet and the parser for its output.
 *
 * <p>The snippet is a single POSIX shell statement. It is a no-op when the docker CLI is missing or
 * the current user may not talk to the daemon, so it never breaks the surrounding collection.</p>
 */
final class DockerMetrics {

    /** Marker printed before the "docker ps -a" state histogram. */
    static final String MARK_PS = "##ps";
    /** Marker printed before the "docker info" summary. */
    static final String MARK_INFO = "##info";
    /** Marker printed before the "docker stats" samples. */
    static final String MARK_STATS = "##stats";

    /**
     * Shell snippet emitting {@link #MARK_PS}, {@link #MARK_INFO} and {@link #MARK_STATS} sections.
     * Every command discards stderr and the whole block is skipped when docker is unavailable.
     */
    static final String COMMAND = "if command -v docker 2>/dev/null >/dev/null; then "
            + "echo '" + MARK_PS + "'; "
            + "docker ps -a --format '{{.State}}' 2>/dev/null | sort | uniq -c; "
            + "echo '" + MARK_INFO + "'; "
            + "docker info --format '{{.ContainersRunning}} {{.ContainersStopped}} {{.Containers}}' 2>/dev/null; "
            + "echo '" + MARK_STATS + "'; "
            + "docker stats --no-stream --format '{{.CPUPerc}};{{.MemUsage}}' 2>/dev/null; fi";

    private DockerMetrics() {
    }

    /** Aggregated docker gauges; every field is nullable when the remote side reported nothing. */
    record Stats(Double total, Double running, Double stopped, Double cpuPct, Double memMb) {
    }

    /** Parses the output produced by {@link #COMMAND}. */
    static Stats parse(List<String> lines) {
        Map<String, Integer> states = new LinkedHashMap<>();
        Double running = null;
        Double stopped = null;
        Double total = null;
        double cpu = 0;
        double mem = 0;
        boolean hasCpu = false;
        boolean hasMem = false;
        String mode = "";
        for (String rawLine : lines) {
            String line = rawLine == null ? "" : rawLine.trim();
            if (line.isEmpty()) {
                continue;
            }
            if (MARK_PS.equals(line) || MARK_INFO.equals(line) || MARK_STATS.equals(line)) {
                mode = line;
                continue;
            }
            switch (mode) {
                case MARK_PS -> {
                    // "   12 running"
                    String[] parts = line.split("\\s+");
                    if (parts.length >= 2) {
                        Double count = PluginSupport.parseDouble(parts[0]);
                        if (count != null) {
                            states.merge(parts[1].toLowerCase(), count.intValue(), Integer::sum);
                        }
                    }
                }
                case MARK_INFO -> {
                    // "3 1 4"
                    String[] parts = line.split("\\s+");
                    if (parts.length >= 3) {
                        running = PluginSupport.parseDouble(parts[0]);
                        stopped = PluginSupport.parseDouble(parts[1]);
                        total = PluginSupport.parseDouble(parts[2]);
                    }
                }
                case MARK_STATS -> {
                    // "12.34%;1.234GiB / 7.775GiB"
                    String[] parts = line.split(";");
                    if (parts.length >= 2) {
                        Double usage = PluginSupport.parseDouble(parts[0]);
                        if (usage != null) {
                            cpu += usage;
                            hasCpu = true;
                        }
                        Double usedMb = parseMemMb(parts[1]);
                        if (usedMb != null) {
                            mem += usedMb;
                            hasMem = true;
                        }
                    }
                }
                default -> {
                }
            }
        }
        if (total == null && !states.isEmpty()) {
            total = (double) states.values().stream().mapToInt(Integer::intValue).sum();
        }
        if (running == null && states.containsKey("running")) {
            running = states.get("running").doubleValue();
        }
        if (stopped == null) {
            Double fromStates = sumStates(states, "exited", "created", "dead");
            if (fromStates != null) {
                stopped = fromStates;
            } else if (total != null && running != null) {
                stopped = Math.max(0.0, total - running);
            }
        }
        return new Stats(total, running, stopped, hasCpu ? cpu : null, hasMem ? mem : null);
    }

    /** Adds the parsed docker gauges to a metric builder; absent values are skipped by the builder. */
    static void addTo(PluginSupport.Builder builder, Stats stats) {
        if (stats == null) {
            return;
        }
        builder.add("docker.container_total", stats.total());
        builder.add("docker.container_running", stats.running());
        builder.add("docker.container_stopped", stats.stopped());
        builder.add("docker.cpu_usage_pct", stats.cpuPct());
        builder.add("docker.mem_used_mb", stats.memMb());
    }

    private static Double sumStates(Map<String, Integer> states, String... names) {
        double sum = 0;
        boolean found = false;
        for (String name : names) {
            Integer value = states.get(name);
            if (value != null) {
                sum += value;
                found = true;
            }
        }
        return found ? sum : null;
    }

    /**
     * Converts one docker "MemUsage" operand such as {@code 12.3MiB} into megabytes. When the whole
     * "12.3MiB / 1GiB" pair is passed in, only the numerator is used.
     */
    static Double parseMemMb(String text) {
        if (text == null) {
            return null;
        }
        String value = text;
        int slash = value.indexOf('/');
        if (slash >= 0) {
            value = value.substring(0, slash);
        }
        value = value.trim();
        if (value.isEmpty()) {
            return null;
        }
        int idx = 0;
        while (idx < value.length()) {
            char ch = value.charAt(idx);
            if (Character.isDigit(ch) || ch == '.' || ch == '-') {
                idx++;
            } else {
                break;
            }
        }
        Double number = PluginSupport.parseDouble(value.substring(0, idx));
        if (number == null) {
            return null;
        }
        String unit = value.substring(idx).trim().toLowerCase();
        double factor = switch (unit) {
            case "kib", "kb", "k" -> 1.0 / 1024.0;
            case "mib", "mb", "m" -> 1.0;
            case "gib", "gb", "g" -> 1024.0;
            case "tib", "tb", "t" -> 1024.0 * 1024.0;
            default -> 1.0 / 1024.0 / 1024.0;
        };
        return number * factor;
    }
}