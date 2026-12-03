package com.gien.monitor.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("cluster")
public class Cluster {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;

    private String compType;

    private String mode;

    private String bizSystem;

    private String remark;

    private LocalDateTime createdAt;
}

