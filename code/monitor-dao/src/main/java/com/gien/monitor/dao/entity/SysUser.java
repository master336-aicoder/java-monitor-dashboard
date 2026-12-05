package com.gien.monitor.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("sys_user")
public class SysUser {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String username;

    private String password;

    private String realName;

    private String email;

    private String phone;

    private String remark;

    private String status;

    private LocalDateTime lastLoginAt;

    private String lastLoginIp;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private Integer deleted;

    /** Bumped whenever every issued token must stop working (disable, password reset, force logout). */
    private Integer tokenVersion;

    private LocalDateTime pwdUpdatedAt;

    private Integer failedAttempts;

    private LocalDateTime lockedUntil;

    private Integer mustChangePassword;
}

