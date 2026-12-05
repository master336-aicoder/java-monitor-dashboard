package com.gien.monitor.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Per-user read marker for a (possibly broadcast) in-app notification.
 */
@Data
@TableName("notify_read")
public class NotifyRead {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private Long messageId;

    private LocalDateTime createdAt;
}