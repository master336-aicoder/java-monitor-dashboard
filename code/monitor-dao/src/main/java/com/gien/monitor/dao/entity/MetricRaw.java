package com.gien.monitor.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("metric_raw")
public class MetricRaw {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String objectType;

    private String objectId;

    private String metricKey;

    private LocalDateTime ts;

    private Double value;

    private String labels;
}

