package com.gien.monitor.common.util;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public final class TimeUtils {

    public static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    public static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private TimeUtils() {
    }

    public static long nowMillis() {
        return System.currentTimeMillis();
    }

    public static long floorTo(long ts, long stepMillis) {
        return ts - Math.floorMod(ts, stepMillis);
    }

    public static String format(long ts) {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(ts), ZONE).format(DATE_TIME);
    }

    public static long parse(String text) {
        return LocalDateTime.parse(text, DATE_TIME).atZone(ZONE).toInstant().toEpochMilli();
    }

    public static long daysAgo(int days) {
        return nowMillis() - days * 86_400_000L;
    }
}
