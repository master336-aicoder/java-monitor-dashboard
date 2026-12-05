package com.gien.monitor.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("metric_definition")
public class MetricDefinition {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String metricKey;

    private String name;

    private String category;

    private String unit;

    private String valueType;

    private String objectType;

    private String description;

    private Integer enabled;

    /** SEED (bundled), MANUAL (maintained in the UI) or AUTO (discovered from ingested data). */
    private String source;

    private String remark;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}

