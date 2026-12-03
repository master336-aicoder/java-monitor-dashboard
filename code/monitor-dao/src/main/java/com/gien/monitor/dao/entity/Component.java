package com.gien.monitor.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("component")
public class Component {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long hostId;

    private String compType;

    private String name;

    private String version;

    private Integer port;

    private String status;

    private Long clusterId;

    private String env;

    private String bizSystem;

    private LocalDateTime lastCheckAt;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}

