package com.gien.monitor.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("agent")
public class AgentInfo {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String agentId;

    private String hostname;

    private String ip;

    private String version;

    private String osType;

    private String status;

    private LocalDateTime lastHeartbeatAt;

    private Integer configVersion;

    private Integer queueSize;

    private Long droppedCount;

    private String tokenHash;

    private LocalDateTime registeredAt;
}

