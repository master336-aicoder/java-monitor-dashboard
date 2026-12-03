package com.gien.monitor.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("notify_channel")
public class NotifyChannel {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;

    private String type;

    private String config;

    private Integer enabled;

    private LocalDateTime createdAt;
}

