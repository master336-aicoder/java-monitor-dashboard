package com.gien.monitor.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("collect_task")
public class CollectTask {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;

    private String pluginCode;

    private String targetType;

    private String targetExpr;

    private String cron;

    private Integer timeoutMs;

    private Integer enabled;

    private String params;

    private LocalDateTime lastRunAt;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}

