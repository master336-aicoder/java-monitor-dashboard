package com.gien.monitor.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("host_tag")
public class HostTag {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long hostId;

    private String tagKey;

    private String tagValue;
}

