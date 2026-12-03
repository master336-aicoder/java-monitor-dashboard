package com.gien.monitor.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("oncall_schedule")
public class OncallSchedule {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;

    private String groupName;

    private String members;

    private String rotation;

    private LocalDateTime startDate;

    private LocalDateTime endDate;
}

