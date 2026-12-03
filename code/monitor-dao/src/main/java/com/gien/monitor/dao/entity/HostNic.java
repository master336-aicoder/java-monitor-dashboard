package com.gien.monitor.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("host_nic")
public class HostNic {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long hostId;

    private String name;

    private String mac;

    private String ipv4;

    private Integer speedMbps;

    private String linkStatus;

    private LocalDateTime collectedAt;
}

