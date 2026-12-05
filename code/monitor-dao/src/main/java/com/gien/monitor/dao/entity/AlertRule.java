package com.gien.monitor.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("alert_rule")
public class AlertRule {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;

    private String objectType;

    private String metricKey;

    private String ruleType;

    private String operator;

    private Double threshold;

    private Integer durationSec;

    /** Escalate when still unacknowledged after N minutes; 0 disables escalation. */
    private Integer escalateMinutes;

    /** Level to raise the incident to on escalation. */
    private String escalateLevel;

    private String level;

    private String expr;

    private String targetScope;

    private Integer enabled;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}

