package com.gien.monitor.alert.engine;

import com.googlecode.aviator.AviatorEvaluator;
import com.googlecode.aviator.Expression;
import com.gien.monitor.common.exception.BizException;
import com.gien.monitor.common.exception.ErrorCode;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Component
public class ExpressionEvaluator {

    public boolean evaluate(String expression, double value, double threshold) {
        if (expression == null || expression.isBlank()) {
            return false;
        }
        try {
            Map<String, Object> env = new HashMap<>();
            env.put("value", value);
            env.put("threshold", threshold);
            Object result = AviatorEvaluator.execute(expression, env, true);
            if (result instanceof Boolean bool) {
                return bool;
            }
            return Boolean.parseBoolean(String.valueOf(result));
        } catch (Exception ex) {
            throw BizException.of(ErrorCode.A4003, ex.getMessage());
        }
    }

    public void validate(String expression) {
        if (expression == null || expression.isBlank()) {
            throw BizException.of(ErrorCode.A4003, "expression is empty");
        }
        try {
            Expression compiled = AviatorEvaluator.compile(expression, true);
            compiled.execute(Map.of("value", 1.0d, "threshold", 1.0d));
        } catch (Exception ex) {
            throw BizException.of(ErrorCode.A4003, ex.getMessage());
        }
    }
}