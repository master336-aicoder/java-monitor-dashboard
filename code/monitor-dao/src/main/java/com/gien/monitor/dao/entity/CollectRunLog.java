package com.gien.monitor.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("collect_run_log")
public class CollectRunLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String runId;

    private String target;

    private String status;

    private Integer costMs;

    private String errorCode;

    private String message;

    private LocalDateTime createdAt;
}

