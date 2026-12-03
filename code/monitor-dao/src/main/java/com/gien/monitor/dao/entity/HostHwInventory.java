package com.gien.monitor.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("host_hw_inventory")
public class HostHwInventory {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long hostId;

    private String cpuModel;

    private Integer cpuSockets;

    private Integer cpuCores;

    private Integer cpuThreads;

    private String memModules;

    private String gpu;

    private Integer diskCount;

    private Integer nicCount;

    private LocalDateTime collectedAt;
}

