package com.gien.monitor.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("os_version_info")
public class OsVersionInfo {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long hostId;

    private String osType;

    private String osName;

    private String osVersion;

    private String buildNo;

    private String kernel;

    private LocalDateTime eolDate;

    private String supportStatus;

    private LocalDateTime collectedAt;
}

