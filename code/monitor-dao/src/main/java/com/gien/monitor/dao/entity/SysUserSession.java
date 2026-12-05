package com.gien.monitor.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * One row per issued access token, so operators can review and revoke online sessions.
 */
@Data
@TableName("sys_user_session")
public class SysUserSession {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String username;

    /** JWT id carried by the access token. */
    private String jti;

    private String ip;

    private String userAgent;

    private LocalDateTime loginAt;

    private LocalDateTime lastActiveAt;

    private LocalDateTime expiresAt;

    private Integer revoked;
}