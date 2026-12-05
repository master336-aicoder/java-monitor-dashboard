package com.gien.monitor.collect.plugin;

import com.gien.monitor.collect.spi.CollectContext;
import com.gien.monitor.collect.spi.CollectResult;
import com.gien.monitor.collect.spi.CollectorPlugin;
import com.gien.monitor.common.metric.MetricPoint;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * MySQL collector using the JDBC driver and SHOW GLOBAL STATUS / VARIABLES.
 */
@Slf4j
@Component
public class MysqlJdbcPlugin implements CollectorPlugin {

    @Override
    public String code() {
        return "jdbc-mysql";
    }

    @Override
    public String name() {
        return "MySQL JDBC Collector";
    }

    @Override
    public String targetType() {
        return "MYSQL";
    }

    @Override
    public boolean testConnection(CollectContext context) {
        try (Connection connection = open(context)) {
            return connection != null && connection.isValid(3);
        } catch (Exception ex) {
            return false;
        }
    }

    @Override
    public CollectResult collect(CollectContext context) {
        long started = System.currentTimeMillis();
        try (Connection connection = open(context)) {
            if (connection == null) {
                return CollectResult.fail("E4201", "mysql connection could not be established", 0);
            }
            Map<String, String> status = query(connection, "SHOW GLOBAL STATUS");
            Map<String, String> variables = query(connection, "SHOW GLOBAL VARIABLES");
            Double slaveDelaySec = slaveDelaySec(connection);
            List<MetricPoint> points = toPoints(PluginSupport.objectId(context), status, variables, slaveDelaySec);
            return CollectResult.ok(points, System.currentTimeMillis() - started);
        } catch (Exception ex) {
            return CollectResult.fail("E4202", "mysql collection failed: " + ex.getMessage(),
                    System.currentTimeMillis() - started);
        }
    }

    /**
     * Replication delay in seconds, read from SHOW REPLICA STATUS (MySQL 8.0.22+) with a fallback to
     * SHOW SLAVE STATUS for older servers.
     *
     * @return the reported delay, or {@code null} when the server is not a replica, the statement is
     *         unsupported or the delay column is NULL (replication thread not running)
     */
    private Double slaveDelaySec(Connection connection) {
        for (String sql : new String[]{"SHOW REPLICA STATUS", "SHOW SLAVE STATUS"}) {
            try (Statement statement = connection.createStatement();
                 ResultSet rs = statement.executeQuery(sql)) {
                if (!rs.next()) {
                    // Statement accepted but no row: this server is not a replica.
                    return null;
                }
                Double delay = column(rs, "Seconds_Behind_Source");
                return delay != null ? delay : column(rs, "Seconds_Behind_Master");
            } catch (Exception ex) {
                log.debug("mysql statement [{}] not usable: {}", sql, ex.getMessage());
            }
        }
        return null;
    }

    private Double column(ResultSet rs, String name) {
        try {
            return PluginSupport.parseDouble(rs.getString(name));
        } catch (Exception ex) {
            return null;
        }
    }

    private List<MetricPoint> toPoints(String target, Map<String, String> status, Map<String, String> variables,
                                       Double slaveDelaySec) {
        PluginSupport.Builder builder = PluginSupport.builder("COMPONENT", target);
        double uptime = num(status.get("Uptime"));
        double questions = num(status.get("Questions"));
        double connections = num(status.get("Threads_connected"));
        double maxConnections = num(variables.get("max_connections"));
        builder.add("mysql.uptime_sec", uptime);
        builder.add("mysql.threads_connected", connections);
        builder.add("mysql.threads_running", num(status.get("Threads_running")));
        builder.add("mysql.max_connections", maxConnections);
        if (maxConnections > 0) {
            builder.add("mysql.connection_usage_pct", connections / maxConnections * 100.0);
        }
        if (uptime > 0) {
            builder.add("mysql.qps", questions / uptime);
        }
        builder.add("mysql.slow_queries", num(status.get("Slow_queries")));
        builder.add("mysql.aborted_connects", num(status.get("Aborted_connects")));
        builder.add("mysql.innodb_row_lock_waits", num(status.get("Innodb_row_lock_waits")));
        double readRequests = num(status.get("Innodb_buffer_pool_read_requests"));
        double diskReads = num(status.get("Innodb_buffer_pool_reads"));
        if (readRequests > 0) {
            builder.add("mysql.buffer_pool_hit_pct", (1 - diskReads / readRequests) * 100.0);
        }
        double poolTotal = num(status.get("Innodb_buffer_pool_pages_total"));
        double poolFree = num(status.get("Innodb_buffer_pool_pages_free"));
        if (poolTotal > 0) {
            builder.add("mysql.buffer_pool_used_pct", (poolTotal - poolFree) / poolTotal * 100.0);
        }
        builder.add("mysql.slave_running", "ON".equalsIgnoreCase(status.getOrDefault("Slave_running", "OFF")) ? 1 : 0);
        // Only replicas report a delay; stand-alone servers leave the metric absent.
        builder.add("mysql.slave_delay_sec", slaveDelaySec);
        return new ArrayList<>(builder.build());
    }

    private double num(String value) {
        Double parsed = PluginSupport.parseDouble(value);
        return parsed == null ? 0 : parsed;
    }

    private Map<String, String> query(Connection connection, String sql) throws Exception {
        Map<String, String> result = new LinkedHashMap<>();
        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {
            while (rs.next()) {
                result.put(rs.getString(1), rs.getString(2));
            }
        }
        return result;
    }

    private Connection open(CollectContext context) throws Exception {
        String user = context.secret("username");
        String password = context.secret("password");
        if (user == null) {
            return null;
        }
        int port = context.getPort() == null ? 3306 : context.getPort();
        String database = context.param("database", "mysql");
        String url = "jdbc:mysql://" + context.getTarget() + ":" + port + "/" + database
                + "?connectTimeout=3000&socketTimeout=5000&useSSL=false&allowPublicKeyRetrieval=true";
        return DriverManager.getConnection(url, user, password == null ? "" : password);
    }
}