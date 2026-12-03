package com.gien.monitor.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("lifecycle_entry")
public class LifecycleEntry {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String productType;

    private String product;

    private String version;

    private LocalDateTime eolDate;

    private String eolStatus;

    private String sourceUrl;

    private String remark;
}

