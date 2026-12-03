package com.gien.monitor.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("report_subscription")
public class ReportSubscription {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;

    private Long templateId;

    private String cron;

    private String receivers;

    private Integer enabled;

    private LocalDateTime lastRunAt;
}

