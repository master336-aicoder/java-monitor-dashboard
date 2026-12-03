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

    private String level;

    private String expr;

    private String targetScope;

    private Integer enabled;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}

