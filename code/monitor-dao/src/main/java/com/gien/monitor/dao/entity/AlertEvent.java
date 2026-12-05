package com.gien.monitor.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("alert_event")
public class AlertEvent {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long ruleId;

    private String ruleName;

    private String objectType;

    private String objectId;

    private String objectName;

    private String metricKey;

    private String level;

    private String status;

    private Double value;

    private Double threshold;

    private LocalDateTime firstAt;

    private LocalDateTime lastAt;

    private LocalDateTime firedAt;

    private LocalDateTime ackAt;

    private String ackBy;

    private Long assigneeId;

    private String assigneeName;

    /** 1 when a silence window muted the breach that opened this incident. */
    private Integer silenced;

    private String escalateLevel;

    private LocalDateTime escalateAt;

    /** Mean time to acknowledge, seconds. */
    private Integer mttaSec;

    /** Mean time to resolve, seconds. */
    private Integer mttrSec;

    private LocalDateTime closeAt;

    private String closeBy;

    private String closeNote;

    private Integer notifyCount;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}

