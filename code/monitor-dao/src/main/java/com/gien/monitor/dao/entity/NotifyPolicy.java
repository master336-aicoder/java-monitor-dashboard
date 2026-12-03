package com.gien.monitor.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("notify_policy")
public class NotifyPolicy {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;

    private String level;

    private String bizSystem;

    private String channelIds;

    private Long oncallId;

    private String timeWindow;

    private Integer enabled;
}

