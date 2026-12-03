package com.gien.monitor.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("os_patch")
public class OsPatch {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long hostId;

    private String patchNo;

    private String title;

    private LocalDateTime installedAt;

    private String source;

    private LocalDateTime collectedAt;
}

