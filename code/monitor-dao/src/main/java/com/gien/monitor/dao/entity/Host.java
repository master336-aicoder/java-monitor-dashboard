package com.gien.monitor.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("host")
public class Host {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String hostname;

    private String ip;

    private String osType;

    private String osName;

    private String osVersion;

    private String osArch;

    private String kernelVersion;

    private String bizSystem;

    private String env;

    private String importance;

    private String owner;

    private String idc;

    private String status;

    private String agentId;

    private String collectMode;

    private Integer cpuCores;

    private Long memTotalMb;

    private Double diskTotalGb;

    private LocalDateTime lastHeartbeatAt;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private Integer deleted;
}

