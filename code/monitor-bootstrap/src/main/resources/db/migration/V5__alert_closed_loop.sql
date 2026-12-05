-- V5: alert closed-loop (assignee, escalation, timeline, silence scope) and the in-app inbox.
-- V1..V4 are immutable (Flyway checksums); every new column, table and seed row lives here.
--
-- MySQL DDL is not transactional, so a failed run leaves the schema half migrated. Every statement
-- below is guarded by information_schema checks and can be re-executed safely.

-- ---------------------------------------------------------------------------
-- 1. alert_event: assignee, silencing flag, escalation stamp, MTTA/MTTR
-- ---------------------------------------------------------------------------
SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'alert_event' AND column_name = 'assignee_id') = 0,
    'ALTER TABLE alert_event ADD COLUMN assignee_id BIGINT NULL COMMENT ''assigned operator id'' AFTER ack_by', 'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'alert_event' AND column_name = 'assignee_name') = 0,
    'ALTER TABLE alert_event ADD COLUMN assignee_name VARCHAR(64) NULL COMMENT ''assigned operator login name'' AFTER assignee_id', 'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'alert_event' AND column_name = 'silenced') = 0,
    'ALTER TABLE alert_event ADD COLUMN silenced TINYINT NOT NULL DEFAULT 0 COMMENT ''1 when the breach was muted by a silence window'' AFTER assignee_name', 'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'alert_event' AND column_name = 'escalate_level') = 0,
    'ALTER TABLE alert_event ADD COLUMN escalate_level VARCHAR(8) NULL COMMENT ''level after escalation'' AFTER silenced', 'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'alert_event' AND column_name = 'escalate_at') = 0,
    'ALTER TABLE alert_event ADD COLUMN escalate_at DATETIME(3) NULL COMMENT ''escalation timestamp'' AFTER escalate_level', 'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'alert_event' AND column_name = 'mtta_sec') = 0,
    'ALTER TABLE alert_event ADD COLUMN mtta_sec INT NULL COMMENT ''mean time to acknowledge, seconds'' AFTER escalate_at', 'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'alert_event' AND column_name = 'mttr_sec') = 0,
    'ALTER TABLE alert_event ADD COLUMN mttr_sec INT NULL COMMENT ''mean time to resolve, seconds'' AFTER mtta_sec', 'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------------------------------------------------------------------------
-- 2. alert_rule: escalation window
-- ---------------------------------------------------------------------------
SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'alert_rule' AND column_name = 'escalate_minutes') = 0,
    'ALTER TABLE alert_rule ADD COLUMN escalate_minutes INT NOT NULL DEFAULT 0 COMMENT ''escalate when still unacknowledged after N minutes, 0 disables'' AFTER duration_sec', 'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'alert_rule' AND column_name = 'escalate_level') = 0,
    'ALTER TABLE alert_rule ADD COLUMN escalate_level VARCHAR(8) NULL COMMENT ''level to raise to on escalation'' AFTER escalate_minutes', 'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------------------------------------------------------------------------
-- 3. alert_silence: object/metric scope and an enabled switch
-- ---------------------------------------------------------------------------
SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'alert_silence' AND column_name = 'object_type') = 0,
    'ALTER TABLE alert_silence ADD COLUMN object_type VARCHAR(32) NULL COMMENT ''HOST / COMPONENT, null means any'' AFTER rule_id', 'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'alert_silence' AND column_name = 'metric_key') = 0,
    'ALTER TABLE alert_silence ADD COLUMN metric_key VARCHAR(128) NULL COMMENT ''metric prefix scope, null means any'' AFTER object_expr', 'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'alert_silence' AND column_name = 'enabled') = 0,
    'ALTER TABLE alert_silence ADD COLUMN enabled TINYINT NOT NULL DEFAULT 1 COMMENT ''1 active'' AFTER reason', 'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------------------------------------------------------------------------
-- 4. alert_event_action: the per-incident timeline (ack, assign, comment, escalate, close)
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS alert_event_action (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT 'primary key',
    event_id    BIGINT       NOT NULL COMMENT 'alert_event.id',
    action      VARCHAR(32)  NOT NULL COMMENT 'ACK / ASSIGN / COMMENT / ESCALATE / CLOSE / NOTIFY / REOPEN',
    content     VARCHAR(1000) NULL COMMENT 'free text or a rendered summary',
    operator    VARCHAR(64)  NULL COMMENT 'login name, SYSTEM for engine driven rows',
    created_at  DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT 'created at',
    PRIMARY KEY (id),
    KEY idx_aea_event (event_id, id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = 'alert incident timeline';

-- ---------------------------------------------------------------------------
-- 5. notify_message: in-app inbox, one row per recipient
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS notify_message (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT 'primary key',
    user_id     BIGINT       NULL COMMENT 'recipient, null means broadcast to every alert viewer',
    title       VARCHAR(255) NOT NULL COMMENT 'headline',
    content     VARCHAR(2000) NULL COMMENT 'body',
    level       VARCHAR(8)   NULL COMMENT 'P1..P4',
    biz_type    VARCHAR(32)  NOT NULL DEFAULT 'ALERT' COMMENT 'ALERT / SYSTEM',
    event_id    BIGINT       NULL COMMENT 'alert_event.id when biz_type = ALERT',
    created_at  DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT 'created at',
    PRIMARY KEY (id),
    KEY idx_nm_user (user_id, id),
    KEY idx_nm_event (event_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = 'in-app notifications';

-- Read state is per user so a broadcast message is not fanned out once per account.
CREATE TABLE IF NOT EXISTS notify_read (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT 'primary key',
    user_id     BIGINT      NOT NULL COMMENT 'reader',
    message_id  BIGINT      NOT NULL COMMENT 'notify_message.id',
    created_at  DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT 'read at',
    PRIMARY KEY (id),
    UNIQUE KEY uk_nr_user_message (user_id, message_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = 'in-app notification read state';