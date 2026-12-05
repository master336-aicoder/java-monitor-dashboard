package com.gien.monitor.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * One row per operator or engine action on an incident, rendered as the alert timeline.
 */
@Data
@TableName("alert_event_action")
public class AlertEventAction {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long eventId;

    /** ACK / ASSIGN / COMMENT / ESCALATE / CLOSE / NOTIFY / REOPEN */
    private String action;

    private String content;

    private String operator;

    private LocalDateTime createdAt;
}