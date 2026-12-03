package com.gien.monitor.bootstrap;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Development-only demo dataset.
 *
 * <p>The platform ships with schema and reference data but no assets, so a fresh
 * dev database renders every page empty. This runner fills a small, realistic
 * dataset (hosts, middleware instances, three hours of metrics and a few alert
 * events) the first time it starts, and does nothing once hosts exist.
 *
 * <p>It is bound to the {@code dev} profile and never runs in production.
 */
@Slf4j
@Component
@Profile("dev")
@Order(20)
@RequiredArgsConstructor
public class DemoDataInitializer implements ApplicationRunner {

    private static final String[][] HOSTS = {
            // hostname, ip, osType, osName, osVersion, bizSystem, env, importance, status, collectMode, cores, memMb, diskGb, idc
            {"app-web-01", "10.20.1.11", "LINUX", "Rocky Linux", "9.4", "门户网站", "PROD", "P1", "ONLINE", "AGENT", "16", "32768", "500", "同城A机房"},
            {"app-web-02", "10.20.1.12", "LINUX", "Rocky Linux", "9.4", "门户网站", "PROD", "P1", "ONLINE", "AGENT", "16", "32768", "500", "同城A机房"},
            {"app-api-01", "10.20.1.21", "LINUX", "CentOS Linux", "7.9", "客户中心", "PROD", "P1", "ONLINE", "AGENT", "32", "65536", "1000", "同城A机房"},
            {"app-api-02", "10.20.1.22", "LINUX", "CentOS Linux", "7.9", "客户中心", "PROD", "P2", "OFFLINE", "AGENT", "32", "65536", "1000", "同城B机房"},
            {"db-mysql-01", "10.20.2.11", "LINUX", "Ubuntu", "22.04", "订单中心", "PROD", "P1", "ONLINE", "AGENTLESS", "32", "131072", "2000", "同城A机房"},
            {"db-redis-01", "10.20.2.21", "LINUX", "Ubuntu", "22.04", "订单中心", "PROD", "P2", "ONLINE", "AGENTLESS", "8", "16384", "200", "同城A机房"},
            {"win-file-01", "10.20.3.11", "WINDOWS", "Windows Server", "2019", "文件共享", "TEST", "P3", "ONLINE", "AGENT", "8", "16384", "2000", "测试机房"},
            {"win-ad-01", "10.20.3.12", "WINDOWS", "Windows Server", "2016", "域控服务", "PROD", "P2", "UNKNOWN", "AGENT", "4", "8192", "200", "测试机房"}
    };

    private static final String[][] COMPONENTS = {
            // hostIndex, compType, name, version, port, status
            {"0", "NGINX", "nginx-web", "1.24.0", "80", "RUNNING"},
            {"1", "NGINX", "nginx-web", "1.24.0", "80", "RUNNING"},
            {"2", "TOMCAT", "tomcat-api", "9.0.89", "8080", "RUNNING"},
            {"3", "TOMCAT", "tomcat-api", "9.0.89", "8080", "STOPPED"},
            {"4", "MYSQL", "mysql-order", "8.0.36", "3306", "RUNNING"},
            {"5", "REDIS", "redis-cache", "7.2.4", "6379", "RUNNING"},
            {"2", "KAFKA", "kafka-broker", "3.6.1", "9092", "RUNNING"},
            {"0", "ELASTICSEARCH", "es-log", "7.17.16", "9200", "ABNORMAL"}
    };

    private static final String[] METRIC_KEYS = {
            "cpu.usage", "mem.usage_pct", "disk.usage_pct", "net.rx_bytes", "net.tx_bytes"
    };

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(ApplicationArguments args) {
        Integer existing = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM host WHERE deleted = 0", Integer.class);
        if (existing != null && existing > 0) {
            log.info("demo dataset skipped: {} host(s) already present", existing);
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        List<Long> hostIds = insertHosts(now);
        insertComponents(hostIds, now);
        int points = insertMetrics(hostIds, now);
        int events = insertAlertEvents(now);
        int tasks = insertCollectTasks(now);
        log.info("demo dataset created: {} hosts, {} metrics, {} alert events, {} collect tasks",
                hostIds.size(), points, events, tasks);
    }

    private int insertCollectTasks(LocalDateTime now) {
        Object[][] tasks = {
                // name, pluginCode, targetType, targetExpr, cron, timeoutMs, enabled, params, minutesAgo
                {"Linux 主机基础指标采集", "ssh-linux", "HOST", "10.20.1.21", "0 */1 * * * ?", 15000, 1,
                        "{\"username\":\"monitor\",\"commands\":[\"cpu\",\"mem\",\"disk\"]}", 1},
                {"Linux 主机基础指标采集(备)", "ssh-linux", "HOST", "10.20.1.22", "0 */1 * * * ?", 15000, 1,
                        "{\"username\":\"monitor\",\"commands\":[\"cpu\",\"mem\",\"disk\"]}", 2},
                {"MySQL 实例状态检查", "jdbc-mysql", "COMPONENT", "db-mysql-01:3306", "0 */2 * * * ?", 10000, 1,
                        "{\"username\":\"monitor\",\"database\":\"mysql\"}", 3},
                {"Redis 实例状态检查", "redis", "COMPONENT", "db-redis-01:6379", "0 */2 * * * ?", 8000, 1, "{}", 4},
                {"Tomcat 健康检查", "http-status", "COMPONENT", "http://10.20.1.21:8080/actuator/health",
                        "0 */1 * * * ?", 5000, 1, "{\"expectStatus\":200}", 1},
                {"核心交换机 SNMP 采集", "snmp", "HOST", "10.20.9.1", "0 */5 * * * ?", 20000, 0,
                        "{\"version\":\"2c\",\"oid\":\"1.3.6.1.2.1.1.3.0\"}", 360}
        };
        for (Object[] t : tasks) {
            jdbcTemplate.update("""
                    INSERT INTO collect_task (name, plugin_code, target_type, target_expr, cron, timeout_ms,
                                              enabled, params, last_run_at, created_at, updated_at)
                    VALUES (?,?,?,?,?,?,?,?,?,?,?)
                    """,
                    t[0], t[1], t[2], t[3], t[4], t[5], t[6], t[7],
                    now.minusMinutes((Integer) t[8]), now, now);
        }
        return tasks.length;
    }

    private List<Long> insertHosts(LocalDateTime now) {
        List<Long> ids = new ArrayList<>();
        for (String[] h : HOSTS) {
            boolean online = "ONLINE".equals(h[8]);
            jdbcTemplate.update("""
                    INSERT INTO host (hostname, ip, os_type, os_name, os_version, os_arch, kernel_version,
                                      biz_system, env, importance, owner, idc, status, agent_id, collect_mode,
                                      cpu_cores, mem_total_mb, disk_total_gb, last_heartbeat_at, created_at, updated_at, deleted)
                    VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,0)
                    """,
                    h[0], h[1], h[2], h[3], h[4], "x86_64", "LINUX".equals(h[2]) ? "5.14.0" : "10.0.17763",
                    h[5], h[6], h[7], "ops-team", h[12], h[8],
                    "AGENT".equals(h[9]) ? "agent-" + h[0] : null, h[9],
                    Integer.parseInt(h[10]), Long.parseLong(h[11]), Double.parseDouble(h[12]),
                    online ? now.minusMinutes(1) : now.minusHours(6), now, now);
            ids.add(jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class));
        }
        return ids;
    }

    private void insertComponents(List<Long> hostIds, LocalDateTime now) {
        for (String[] c : COMPONENTS) {
            Long hostId = hostIds.get(Integer.parseInt(c[0]));
            jdbcTemplate.update("""
                    INSERT INTO component (host_id, comp_type, name, version, port, status, env, biz_system,
                                           last_check_at, created_at, updated_at)
                    VALUES (?,?,?,?,?,?,?,?,?,?,?)
                    """,
                    hostId, c[1], c[2], c[3], Integer.parseInt(c[4]), c[5], "PROD", "核心交易",
                    now.minusMinutes(2), now, now);
        }
    }

    private int insertMetrics(List<Long> hostIds, LocalDateTime now) {
        Random random = new Random(20261203L);
        List<Object[]> batch = new ArrayList<>();
        LocalDateTime start = now.minusHours(3).withSecond(0).withNano(0);
        for (int i = 0; i < hostIds.size(); i++) {
            String objectId = String.valueOf(hostIds.get(i));
            double cpuBase = 18 + i * 6;
            double memBase = 42 + i * 4;
            for (LocalDateTime ts = start; ts.isBefore(now); ts = ts.plusMinutes(1)) {
                double wave = Math.sin((double) java.time.Duration.between(start, ts).toMinutes() / 24.0);
                for (String key : METRIC_KEYS) {
                    double value;
                    switch (key) {
                        case "cpu.usage" -> value = clamp(cpuBase + wave * 12 + random.nextGaussian() * 4);
                        case "mem.usage_pct" -> value = clamp(memBase + wave * 6 + random.nextGaussian() * 2);
                        case "disk.usage_pct" -> value = clamp(55 + i * 2 + random.nextGaussian());
                        case "net.rx_bytes" -> value = Math.max(0, 4_000_000 + wave * 1_500_000 + random.nextGaussian() * 300_000);
                        default -> value = Math.max(0, 3_200_000 + wave * 1_200_000 + random.nextGaussian() * 260_000);
                    }
                    batch.add(new Object[]{"HOST", objectId, key, ts, Math.round(value * 100) / 100.0, null});
                }
            }
        }
        jdbcTemplate.batchUpdate("""
                INSERT INTO metric_raw (object_type, object_id, metric_key, ts, value, labels)
                VALUES (?,?,?,?,?,?)
                """, batch);
        return batch.size();
    }

    private int insertAlertEvents(LocalDateTime now) {
        Object[][] events = {
                // ruleName, objectName, metricKey, level, status, value, threshold, minutesAgo
                {"主机 CPU 使用率过高", "app-api-01", "cpu.usage", "P1", "FIRING", 92.4, 90.0, 35},
                {"主机内存使用率过高", "db-mysql-01", "mem.usage_pct", "P2", "FIRING", 88.1, 85.0, 120},
                {"磁盘使用率过高", "app-web-02", "disk.usage_pct", "P2", "ACK", 91.7, 90.0, 300},
                {"中间件端口不可达", "tomcat-api", "component.status", "P1", "FIRING", 0.0, 1.0, 12},
                {"主机心跳丢失", "app-api-02", "os.uptime_sec", "P3", "RESOLVED", 0.0, 1.0, 900}
        };
        int count = 0;
        for (Object[] e : events) {
            LocalDateTime firstAt = now.minusMinutes((Integer) e[7]);
            LocalDateTime firedAt = firstAt.plusMinutes(1);
            jdbcTemplate.update("""
                    INSERT INTO alert_event (rule_id, rule_name, object_type, object_id, object_name, metric_key,
                                             level, status, value, threshold, first_at, last_at, fired_at,
                                             ack_at, ack_by, notify_count, created_at, updated_at)
                    VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
                    """,
                    0L, e[0], "HOST", "0", e[1], e[2], e[3], e[4], e[5], e[6],
                    firstAt, now.minusMinutes(1), firedAt,
                    "ACK".equals(e[4]) ? firedAt.plusMinutes(5) : null,
                    "ACK".equals(e[4]) ? "admin" : null,
                    1, firstAt, now);
            count++;
        }
        return count;
    }

    private static double clamp(double value) {
        return Math.max(0.5, Math.min(99.5, value));
    }
}