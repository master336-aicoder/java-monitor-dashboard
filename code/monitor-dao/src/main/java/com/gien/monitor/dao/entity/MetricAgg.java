package com.gien.monitor.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("metric_agg")
public class MetricAgg {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String objectType;

    private String objectId;

    private String metricKey;

    private LocalDateTime ts;

    private Double valueMin;

    private Double valueMax;

    private Double valueAvg;

    private Double valueSum;

    private Integer sampleCount;
}

