package com.gien.monitor.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("host_disk")
public class HostDisk {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long hostId;

    private String device;

    private String mountPoint;

    private String fsType;

    private Double totalGb;

    private Double usedGb;

    private Double usedPct;

    private LocalDateTime collectedAt;
}

