package com.gien.monitor.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("report_task")
public class ReportTask {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long templateId;

    private String name;

    private String params;

    private String status;

    private String filePath;

    private Long fileSize;

    private String downloadToken;

    private LocalDateTime expireAt;

    private LocalDateTime createdAt;

    private LocalDateTime finishedAt;
}

