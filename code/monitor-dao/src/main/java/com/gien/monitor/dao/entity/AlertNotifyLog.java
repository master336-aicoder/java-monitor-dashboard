package com.gien.monitor.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("alert_notify_log")
public class AlertNotifyLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long eventId;

    private Long channelId;

    private String channelType;

    private String target;

    private String status;

    private String error;

    private Integer costMs;

    private LocalDateTime createdAt;
}

