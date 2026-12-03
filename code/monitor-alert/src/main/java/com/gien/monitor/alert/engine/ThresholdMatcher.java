package com.gien.monitor.alert.engine;

import org.springframework.stereotype.Component;

@Component
public class ThresholdMatcher {

    public boolean match(String operator, double value, double threshold) {
        if (operator == null) {
            return false;
        }
        return switch (operator.toUpperCase()) {
            case "GT", ">" -> value > threshold;
            case "GTE", ">=" -> value >= threshold;
            case "LT", "<" -> value < threshold;
            case "LTE", "<=" -> value <= threshold;
            case "EQ", "==" -> Double.compare(value, threshold) == 0;
            case "NE", "!=" -> Double.compare(value, threshold) != 0;
            default -> false;
        };
    }
}