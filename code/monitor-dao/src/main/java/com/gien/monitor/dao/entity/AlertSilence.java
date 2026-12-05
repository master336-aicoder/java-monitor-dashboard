package com.gien.monitor.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("alert_silence")
public class AlertSilence {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long ruleId;

    /** HOST / COMPONENT, null means any object type. */
    private String objectType;

    private String objectExpr;

    /** Metric key prefix, null means any metric. */
    private String metricKey;

    private LocalDateTime startAt;

    private LocalDateTime endAt;

    private String reason;

    private Integer enabled;

    private String createdBy;

    private LocalDateTime createdAt;
}

