package com.gien.monitor.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("collect_run")
public class CollectRun {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long taskId;

    private String runId;

    private String status;

    private LocalDateTime startedAt;

    private LocalDateTime finishedAt;

    private Integer totalCount;

    private Integer successCount;

    private Integer failCount;

    private String message;
}

