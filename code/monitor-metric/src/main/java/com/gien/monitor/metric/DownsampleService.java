package com.gien.monitor.metric;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Rolls raw samples up the storage tiers: raw -> 1m -> 5m -> 1h, and purges expired partitions data.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DownsampleService {

    private final JdbcTemplate jdbcTemplate;

    @Value("${monitor.metric.retention.raw-days:15}")
    private int rawDays;

    @Value("${monitor.metric.retention.one-minute-days:90}")
    private int oneMinuteDays;

    @Value("${monitor.metric.retention.five-minute-days:365}")
    private int fiveMinuteDays;

    @Value("${monitor.metric.retention.one-hour-days:1095}")
    private int oneHourDays;

    @Scheduled(cron = "0 * * * * ?")
    public void rollupRawToOneMinute() {
        LocalDateTime end = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES);
        LocalDateTime start = end.minusMinutes(15);
        rollup("metric_raw", "metric_1m", start, end, "%Y-%m-%d %H:%i:00");
    }

    @Scheduled(cron = "0 5 * * * ?")
    public void rollupOneMinuteToFiveMinute() {
        LocalDateTime end = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES).withMinute(0);
        LocalDateTime start = end.minusHours(6);
        rollup("metric_1m", "metric_5m", start, end, "%Y-%m-%d %H:%i:00");
    }

    @Scheduled(cron = "0 10 * * * ?")
    public void rollupFiveMinuteToOneHour() {
        LocalDateTime end = LocalDateTime.now().truncatedTo(ChronoUnit.HOURS);
        LocalDateTime start = end.minusDays(3);
        rollup("metric_5m", "metric_1h", start, end, "%Y-%m-%d %H:00:00");
    }

    @Scheduled(cron = "0 30 3 * * ?")
    public void purgeExpired() {
        deleteBefore("metric_raw", LocalDateTime.now().minusDays(rawDays));
        deleteBefore("metric_1m", LocalDateTime.now().minusDays(oneMinuteDays));
        deleteBefore("metric_5m", LocalDateTime.now().minusDays(fiveMinuteDays));
        deleteBefore("metric_1h", LocalDateTime.now().minusDays(oneHourDays));
    }

    private void rollup(String source, String target, LocalDateTime start, LocalDateTime end, String bucketFormat) {
        String sql = "INSERT INTO " + target
                + " (object_type, object_id, metric_key, ts, value_min, value_max, value_avg, value_sum, sample_count) "
                + "SELECT object_type, object_id, metric_key, DATE_FORMAT(ts, '" + bucketFormat + "'), "
                + "MIN(value), MAX(value), AVG(value), SUM(value), COUNT(*) FROM " + source + " "
                + "WHERE ts >= ? AND ts < ? "
                + "GROUP BY object_type, object_id, metric_key, DATE_FORMAT(ts, '" + bucketFormat + "') "
                + "ON DUPLICATE KEY UPDATE value_min = VALUES(value_min), value_max = VALUES(value_max), "
                + "value_avg = VALUES(value_avg), value_sum = VALUES(value_sum), sample_count = VALUES(sample_count)";
        try {
            int rows = jdbcTemplate.update(sql, Timestamp.valueOf(start), Timestamp.valueOf(end));
            if (rows > 0) {
                log.debug("rollup {} -> {} rows={}", source, target, rows);
            }
        } catch (Exception ex) {
            log.warn("rollup {} -> {} failed: {}", source, target, ex.getMessage());
        }
    }

    private void deleteBefore(String table, LocalDateTime before) {
        try {
            Integer rows = jdbcTemplate.update("DELETE FROM " + table + " WHERE ts < ?", Timestamp.valueOf(before));
            log.info("purged {} rows from {}", rows, table);
        } catch (Exception ex) {
            log.warn("purge {} failed: {}", table, ex.getMessage());
        }
    }
}