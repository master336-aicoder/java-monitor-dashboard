-- V4: user subsystem hardening (password policy, lockout, sessions) and metric catalog extension.
-- V1/V2/V3 are immutable (Flyway checksums); every new column, table and seed row lives here.
--
-- MySQL DDL is not transactional, so a failed run leaves the schema half migrated. Every statement
-- below is therefore guarded by information_schema checks (or INSERT ... WHERE NOT EXISTS) and can be
-- re-executed safely.

-- ---------------------------------------------------------------------------
-- 1. sys_user: password policy, lockout, token version, profile extras
-- ---------------------------------------------------------------------------
SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'sys_user' AND column_name = 'remark') = 0,
    'ALTER TABLE sys_user ADD COLUMN remark VARCHAR(255) NULL COMMENT ''operator note'' AFTER phone', 'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'sys_user' AND column_name = 'token_version') = 0,
    'ALTER TABLE sys_user ADD COLUMN token_version INT NOT NULL DEFAULT 0 COMMENT ''bumped to invalidate issued JWTs'' AFTER deleted', 'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'sys_user' AND column_name = 'pwd_updated_at') = 0,
    'ALTER TABLE sys_user ADD COLUMN pwd_updated_at DATETIME(3) NULL COMMENT ''last password change'' AFTER token_version', 'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'sys_user' AND column_name = 'failed_attempts') = 0,
    'ALTER TABLE sys_user ADD COLUMN failed_attempts INT NOT NULL DEFAULT 0 COMMENT ''consecutive login failures'' AFTER pwd_updated_at', 'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'sys_user' AND column_name = 'locked_until') = 0,
    'ALTER TABLE sys_user ADD COLUMN locked_until DATETIME(3) NULL COMMENT ''lockout expiry, null when unlocked'' AFTER failed_attempts', 'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'sys_user' AND column_name = 'must_change_password') = 0,
    'ALTER TABLE sys_user ADD COLUMN must_change_password TINYINT NOT NULL DEFAULT 0 COMMENT ''force password change on next login'' AFTER locked_until', 'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'sys_user' AND column_name = 'last_login_ip') = 0,
    'ALTER TABLE sys_user ADD COLUMN last_login_ip VARCHAR(64) NULL COMMENT ''last successful login ip'' AFTER last_login_at', 'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

UPDATE sys_user SET pwd_updated_at = created_at WHERE pwd_updated_at IS NULL;

-- ---------------------------------------------------------------------------
-- 2. sys_user_session: online session registry (one row per issued access token)
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS sys_user_session (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    username VARCHAR(255) NULL,
    jti VARCHAR(64) NOT NULL COMMENT 'JWT id of the access token',
    ip VARCHAR(64) NULL,
    user_agent VARCHAR(255) NULL,
    login_at DATETIME(3) NOT NULL,
    last_active_at DATETIME(3) NOT NULL,
    expires_at DATETIME(3) NOT NULL,
    revoked TINYINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_session_jti (jti),
    KEY idx_user_session_user (user_id, revoked),
    KEY idx_user_session_expire (expires_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT 'online sessions for user management';

-- ---------------------------------------------------------------------------
-- 3. metric_definition: catalog metadata (source, remark, audit column)
-- ---------------------------------------------------------------------------
ALTER TABLE metric_definition
    MODIFY COLUMN metric_key VARCHAR(128) NOT NULL,
    MODIFY COLUMN name VARCHAR(128) NOT NULL,
    MODIFY COLUMN category VARCHAR(64) NULL,
    MODIFY COLUMN unit VARCHAR(32) NULL,
    MODIFY COLUMN value_type VARCHAR(16) NULL DEFAULT 'GAUGE',
    MODIFY COLUMN object_type VARCHAR(16) NOT NULL,
    MODIFY COLUMN enabled INT NULL DEFAULT 1;

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'metric_definition' AND column_name = 'source') = 0,
    'ALTER TABLE metric_definition ADD COLUMN source VARCHAR(16) NOT NULL DEFAULT ''SEED'' COMMENT ''SEED / MANUAL / AUTO'' AFTER enabled', 'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'metric_definition' AND column_name = 'remark') = 0,
    'ALTER TABLE metric_definition ADD COLUMN remark VARCHAR(255) NULL AFTER source', 'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'metric_definition' AND column_name = 'created_at') = 0,
    'ALTER TABLE metric_definition ADD COLUMN created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) AFTER remark', 'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'metric_definition' AND column_name = 'updated_at') = 0,
    'ALTER TABLE metric_definition ADD COLUMN updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) AFTER created_at', 'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.statistics
                WHERE table_schema = DATABASE() AND table_name = 'metric_definition'
                  AND index_name = 'uk_metric_definition_key') = 0,
    'ALTER TABLE metric_definition ADD UNIQUE KEY uk_metric_definition_key (metric_key)', 'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

UPDATE metric_definition SET source = 'SEED', enabled = 1 WHERE enabled IS NULL;

-- ---------------------------------------------------------------------------
-- 4. security policy defaults (editable from configuration UI)
-- ---------------------------------------------------------------------------
INSERT INTO sys_config (cfg_key, cfg_value, remark)
SELECT * FROM (
    SELECT 'security.password.min-length' AS cfg_key, '8' AS cfg_value, '密码最小长度' AS remark
    UNION ALL SELECT 'security.password.complexity', '3', '密码复杂度：大写/小写/数字/符号中需满足的类别数（0 表示不校验）'
    UNION ALL SELECT 'security.password.expire-days', '0', '密码有效期天数，0 表示永不过期'
    UNION ALL SELECT 'security.login.max-failures', '5', '连续登录失败达到该次数后锁定账号'
    UNION ALL SELECT 'security.login.lock-minutes', '15', '账号锁定时长（分钟）'
    UNION ALL SELECT 'security.session.max-per-user', '5', '同一账号允许的并发在线会话数，0 表示不限制'
) AS defaults
WHERE NOT EXISTS (SELECT 1 FROM sys_config existing WHERE existing.cfg_key = defaults.cfg_key);

-- ---------------------------------------------------------------------------
-- 5. localize role and permission display names
-- ---------------------------------------------------------------------------
UPDATE sys_role SET name = '系统管理员', remark = '拥有全部权限' WHERE code = 'ADMIN';
UPDATE sys_role SET name = '运维工程师', remark = '日常运维与告警处理' WHERE code = 'OPS';
UPDATE sys_role SET name = '只读用户', remark = '仅可查看监控数据' WHERE code = 'VIEWER';

UPDATE sys_permission SET name = '查看仪表盘' WHERE code = 'dashboard:view';
UPDATE sys_permission SET name = '查看总览' WHERE code = 'overview:view';
UPDATE sys_permission SET name = '查看主机' WHERE code = 'host:view';
UPDATE sys_permission SET name = '编辑主机' WHERE code = 'host:edit';
UPDATE sys_permission SET name = '查看组件' WHERE code = 'component:view';
UPDATE sys_permission SET name = '编辑组件' WHERE code = 'component:edit';
UPDATE sys_permission SET name = '查看生命周期' WHERE code = 'lifecycle:view';
UPDATE sys_permission SET name = '编辑生命周期' WHERE code = 'lifecycle:edit';
UPDATE sys_permission SET name = '查看采集任务' WHERE code = 'collect:view';
UPDATE sys_permission SET name = '编辑采集任务' WHERE code = 'collect:edit';
UPDATE sys_permission SET name = '查看指标' WHERE code = 'metric:view';
UPDATE sys_permission SET name = '查看告警' WHERE code = 'alert:view';
UPDATE sys_permission SET name = '处理告警' WHERE code = 'alert:edit';
UPDATE sys_permission SET name = '管理告警规则' WHERE code = 'alert:rule';
UPDATE sys_permission SET name = '查看通知配置' WHERE code = 'notify:view';
UPDATE sys_permission SET name = '编辑通知配置' WHERE code = 'notify:edit';
UPDATE sys_permission SET name = '查看报表' WHERE code = 'report:view';
UPDATE sys_permission SET name = '管理报表' WHERE code = 'report:edit';
UPDATE sys_permission SET name = '管理用户' WHERE code = 'system:user';
UPDATE sys_permission SET name = '管理角色' WHERE code = 'system:role';
UPDATE sys_permission SET name = '管理配置' WHERE code = 'system:config';
UPDATE sys_permission SET name = '查看审计日志' WHERE code = 'system:audit';

-- metric editing is a first class permission now that definitions can be maintained from the UI
INSERT INTO sys_permission (code, name, sort_no)
SELECT 'metric:edit', '编辑指标', 71 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'metric:edit');

INSERT INTO sys_role_permission (role_id, permission_code)
SELECT 2, 'metric:edit' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_permission WHERE role_id = 2 AND permission_code = 'metric:edit');

-- ---------------------------------------------------------------------------
-- 6. complete the metric catalog: middleware gaps + host deep metrics + docker
--    (mem.available_mb and disk.inode_usage_pct are already seeded by V2)
-- ---------------------------------------------------------------------------
INSERT INTO metric_definition (metric_key, name, category, unit, value_type, object_type, description, enabled, source) VALUES
    ('nginx.accepts', 'Nginx 累计接受连接数', 'MIDDLEWARE', 'count', 'COUNTER', 'COMPONENT', 'Nginx stub_status 的 accepts 累计值', 1, 'SEED'),
    ('nginx.handled', 'Nginx 累计处理连接数', 'MIDDLEWARE', 'count', 'COUNTER', 'COMPONENT', 'Nginx stub_status 的 handled 累计值', 1, 'SEED'),
    ('redis.db0_keys', 'Redis db0 键数量', 'MIDDLEWARE', 'count', 'GAUGE', 'COMPONENT', 'INFO keyspace 中 db0 的 keys 数量', 1, 'SEED'),
    ('redis.db2_keys', 'Redis db2 键数量', 'MIDDLEWARE', 'count', 'GAUGE', 'COMPONENT', 'INFO keyspace 中 db2 的 keys 数量', 1, 'SEED'),
    ('mysql.slave_delay_sec', 'MySQL 主从延迟', 'MIDDLEWARE', 's', 'GAUGE', 'COMPONENT', 'SHOW REPLICA STATUS 的 Seconds_Behind_Source，仅从库上报', 1, 'SEED'),
    ('tcp.established', 'TCP 已建立连接数', 'NETWORK', 'count', 'GAUGE', 'HOST', '/proc/net/tcp 中状态为 ESTABLISHED 的连接数', 1, 'SEED'),
    ('tcp.listen', 'TCP 监听端口数', 'NETWORK', 'count', 'GAUGE', 'HOST', '/proc/net/tcp 中状态为 LISTEN 的套接字数量', 1, 'SEED'),
    ('tcp.time_wait', 'TCP TIME_WAIT 连接数', 'NETWORK', 'count', 'GAUGE', 'HOST', '/proc/net/tcp 中状态为 TIME_WAIT 的连接数', 1, 'SEED'),
    ('process.count', '进程总数', 'PROCESS', 'count', 'GAUGE', 'HOST', '当前系统进程数量', 1, 'SEED'),
    ('os.fd_used', '已分配文件句柄数', 'OS', 'count', 'GAUGE', 'HOST', '/proc/sys/fs/file-nr 第一列，系统已分配文件句柄', 1, 'SEED'),
    ('disk.io_read_kb', '磁盘累计读取量', 'DISK', 'KB', 'COUNTER', 'HOST', '/proc/diskstats 读扇区换算，累计计数器', 1, 'SEED'),
    ('disk.io_write_kb', '磁盘累计写入量', 'DISK', 'KB', 'COUNTER', 'HOST', '/proc/diskstats 写扇区换算，累计计数器', 1, 'SEED'),
    ('docker.container_total', '容器总数', 'DOCKER', 'count', 'GAUGE', 'HOST', 'Docker 主机上的容器总数（含已停止）', 1, 'SEED'),
    ('docker.container_running', '运行中容器数', 'DOCKER', 'count', 'GAUGE', 'HOST', '状态为 running 的容器数量', 1, 'SEED'),
    ('docker.container_stopped', '已停止容器数', 'DOCKER', 'count', 'GAUGE', 'HOST', '状态非 running 的容器数量', 1, 'SEED'),
    ('docker.cpu_usage_pct', '容器 CPU 使用率', 'DOCKER', '%', 'GAUGE', 'HOST', '所有运行中容器 CPU 使用率之和', 1, 'SEED'),
    ('docker.mem_used_mb', '容器内存使用量', 'DOCKER', 'MB', 'GAUGE', 'HOST', '所有运行中容器内存使用量之和', 1, 'SEED')
ON DUPLICATE KEY UPDATE name = VALUES(name), enabled = VALUES(enabled);