-- ---------------------------------------------------------------------------
-- V2: baseline reference data (roles, permissions, dictionaries, metric
-- definitions, alert rules, lifecycle catalogue, report templates)
-- The administrator account is created at first start by AdminInitializer.
-- ---------------------------------------------------------------------------

INSERT INTO sys_role (code, name, remark) VALUES
  ('ADMIN', 'Platform administrator', 'Full access, permissions resolved as *'),
  ('OPS', 'Operations engineer', 'Asset, collection, alert and report operations'),
  ('VIEWER', 'Read only', 'Dashboard and query access only')
ON DUPLICATE KEY UPDATE name = VALUES(name);

INSERT INTO sys_permission (code, name, type, parent_code, path, icon, sort_no) VALUES
  ('dashboard:view', 'View dashboards', 'MENU', NULL, '/dashboard', 'bi-grid', 10),
  ('overview:view', 'View overview', 'MENU', NULL, '/', 'speedometer2', 20),
  ('host:view', 'View hosts', 'MENU', 'asset', '/hosts', 'hdd-network', 30),
  ('host:edit', 'Edit hosts', 'BUTTON', 'host:view', NULL, NULL, 31),
  ('component:view', 'View components', 'MENU', 'asset', '/components', 'boxes', 40),
  ('component:edit', 'Edit components', 'BUTTON', 'component:view', NULL, NULL, 41),
  ('lifecycle:view', 'View lifecycle', 'MENU', 'asset', '/lifecycle', 'calendar-event', 50),
  ('lifecycle:edit', 'Edit lifecycle', 'BUTTON', 'lifecycle:view', NULL, NULL, 51),
  ('collect:view', 'View collection tasks', 'MENU', 'collect', '/collect-tasks', 'arrow-repeat', 60),
  ('collect:edit', 'Edit collection tasks', 'BUTTON', 'collect:view', NULL, NULL, 61),
  ('metric:view', 'View metrics', 'MENU', 'collect', '/metrics', 'graph-up', 70),
  ('alert:view', 'View alerts', 'MENU', 'alert', '/alerts', 'bell', 80),
  ('alert:edit', 'Acknowledge and close alerts', 'BUTTON', 'alert:view', NULL, NULL, 81),
  ('alert:rule', 'Manage alert rules', 'MENU', 'alert', '/alert-rules', 'sliders', 90),
  ('notify:view', 'View notification settings', 'MENU', 'alert', '/notify', 'send', 100),
  ('notify:edit', 'Edit notification settings', 'BUTTON', 'notify:view', NULL, NULL, 101),
  ('report:view', 'View reports', 'MENU', 'report', '/reports', 'file-earmark-text', 110),
  ('report:edit', 'Manage reports', 'BUTTON', 'report:view', NULL, NULL, 111),
  ('system:user', 'Manage users', 'MENU', 'system', '/users', 'people', 120),
  ('system:role', 'Manage roles', 'MENU', 'system', '/roles', 'shield-lock', 130),
  ('system:config', 'Manage configuration', 'MENU', 'system', '/configs', 'gear', 140),
  ('system:audit', 'View audit log', 'MENU', 'system', '/audit-logs', 'journal-text', 150)
ON DUPLICATE KEY UPDATE name = VALUES(name);

INSERT INTO sys_role_permission (role_id, permission_code)
SELECT r.id, p.code FROM sys_role r JOIN sys_permission p
WHERE r.code = 'OPS' AND p.code NOT IN ('system:user', 'system:role', 'system:config')
ON DUPLICATE KEY UPDATE permission_code = VALUES(permission_code);

INSERT INTO sys_role_permission (role_id, permission_code)
SELECT r.id, p.code FROM sys_role r JOIN sys_permission p
WHERE r.code = 'VIEWER' AND p.code IN ('dashboard:view', 'overview:view', 'host:view', 'component:view',
                                       'lifecycle:view', 'collect:view', 'metric:view', 'alert:view', 'report:view')
ON DUPLICATE KEY UPDATE permission_code = VALUES(permission_code);

INSERT INTO sys_dict (dict_code, item_value, item_label, sort_no) VALUES
  ('os_type', 'LINUX', 'Linux', 10),
  ('os_type', 'WINDOWS', 'Windows', 20),
  ('os_type', 'AIX', 'AIX', 30),
  ('os_type', 'SOLARIS', 'Solaris', 40),
  ('env', 'PROD', 'Production', 10),
  ('env', 'UAT', 'UAT', 20),
  ('env', 'SIT', 'SIT', 30),
  ('env', 'DEV', 'Development', 40),
  ('importance', 'P1', 'Critical', 10),
  ('importance', 'P2', 'Important', 20),
  ('importance', 'P3', 'Normal', 30),
  ('importance', 'P4', 'Low', 40),
  ('comp_type', 'MYSQL', 'MySQL', 10),
  ('comp_type', 'REDIS', 'Redis', 20),
  ('comp_type', 'NGINX', 'Nginx', 30),
  ('comp_type', 'TOMCAT', 'Tomcat', 40),
  ('comp_type', 'KAFKA', 'Kafka', 50),
  ('comp_type', 'ROCKETMQ', 'RocketMQ', 60),
  ('comp_type', 'ELASTICSEARCH', 'Elasticsearch', 70),
  ('comp_type', 'ZOOKEEPER', 'ZooKeeper', 80),
  ('comp_type', 'NACOS', 'Nacos', 90),
  ('comp_type', 'RABBITMQ', 'RabbitMQ', 100),
  ('comp_type', 'ORACLE', 'Oracle', 110),
  ('comp_type', 'POSTGRESQL', 'PostgreSQL', 120),
  ('comp_type', 'OTHER', 'Other', 999),
  ('collect_mode', 'AGENT', 'Agent', 10),
  ('collect_mode', 'AGENTLESS', 'Agentless', 20),
  ('host_status', 'ONLINE', 'Online', 10),
  ('host_status', 'OFFLINE', 'Offline', 20),
  ('host_status', 'UNKNOWN', 'Unknown', 30),
  ('alert_level', 'P1', 'P1 Critical', 10),
  ('alert_level', 'P2', 'P2 Major', 20),
  ('alert_level', 'P3', 'P3 Minor', 30),
  ('alert_level', 'P4', 'P4 Info', 40),
  ('alert_status', 'PENDING', 'Pending', 10),
  ('alert_status', 'FIRING', 'Firing', 20),
  ('alert_status', 'ACK', 'Acknowledged', 30),
  ('alert_status', 'RESOLVED', 'Resolved', 40),
  ('alert_status', 'CLOSED', 'Closed', 50),
  ('rule_type', 'THRESHOLD', 'Threshold', 10),
  ('rule_type', 'BASELINE', 'Baseline deviation', 20),
  ('rule_type', 'EXPRESSION', 'Expression', 30),
  ('rule_type', 'NO_DATA', 'No data', 40)
ON DUPLICATE KEY UPDATE item_label = VALUES(item_label);

INSERT INTO sys_config (cfg_key, cfg_value, remark) VALUES
  ('collect.default.interval', '60', 'Default collection interval in seconds'),
  ('alert.notify.enabled', 'true', 'Global notification switch'),
  ('alert.silence.window', '300', 'Default silence window in seconds'),
  ('metric.retention.raw', '15', 'Raw metric retention in days'),
  ('report.output.dir', './data/reports', 'Report output directory'),
  ('agent.heartbeat.timeout', '180', 'Agent offline threshold in seconds')
ON DUPLICATE KEY UPDATE cfg_value = VALUES(cfg_value);

INSERT INTO metric_definition (metric_key, name, category, unit, value_type, object_type, description, enabled) VALUES
  ('cpu.usage', 'CPU utilisation', 'CPU', '%', 'GAUGE', 'HOST', 'Host CPU busy percentage', 1),
  ('cpu.load1', 'Load average 1m', 'CPU', '', 'GAUGE', 'HOST', 'One minute load average', 1),
  ('cpu.load5', 'Load average 5m', 'CPU', '', 'GAUGE', 'HOST', 'Five minute load average', 1),
  ('cpu.load15', 'Load average 15m', 'CPU', '', 'GAUGE', 'HOST', 'Fifteen minute load average', 1),
  ('cpu.cores', 'CPU cores', 'CPU', 'count', 'GAUGE', 'HOST', 'Logical CPU count', 1),
  ('mem.total_mb', 'Memory total', 'MEMORY', 'MB', 'GAUGE', 'HOST', 'Total memory in MB', 1),
  ('mem.used_mb', 'Memory used', 'MEMORY', 'MB', 'GAUGE', 'HOST', 'Used memory in MB', 1),
  ('mem.usage_pct', 'Memory utilisation', 'MEMORY', '%', 'GAUGE', 'HOST', 'Memory usage percentage', 1),
  ('mem.available_mb', 'Memory available', 'MEMORY', 'MB', 'GAUGE', 'HOST', 'Available memory in MB', 1),
  ('swap.usage_pct', 'Swap utilisation', 'MEMORY', '%', 'GAUGE', 'HOST', 'Swap usage percentage', 1),
  ('disk.usage_pct', 'Disk utilisation', 'DISK', '%', 'GAUGE', 'HOST', 'Root filesystem usage percentage', 1),
  ('disk.used_gb', 'Disk used', 'DISK', 'GB', 'GAUGE', 'HOST', 'Root filesystem used space', 1),
  ('disk.total_gb', 'Disk total', 'DISK', 'GB', 'GAUGE', 'HOST', 'Root filesystem total space', 1),
  ('disk.inode_usage_pct', 'Inode utilisation', 'DISK', '%', 'GAUGE', 'HOST', 'Root filesystem inode usage', 1),
  ('net.rx_bytes', 'Network received', 'NETWORK', 'bytes', 'COUNTER', 'HOST', 'Cumulative received bytes', 1),
  ('net.tx_bytes', 'Network transmitted', 'NETWORK', 'bytes', 'COUNTER', 'HOST', 'Cumulative transmitted bytes', 1),
  ('os.uptime_sec', 'Uptime', 'OS', 's', 'GAUGE', 'HOST', 'Host uptime in seconds', 1),
  ('os.version_major', 'OS major version', 'OS', '', 'GAUGE', 'HOST', 'Parsed OS major version', 1),
  ('http.status_code', 'HTTP status code', 'HTTP', '', 'GAUGE', 'COMPONENT', 'Last HTTP probe status code', 1),
  ('http.response_ms', 'HTTP response time', 'HTTP', 'ms', 'GAUGE', 'COMPONENT', 'HTTP probe latency', 1),
  ('http.available', 'HTTP available', 'HTTP', '', 'GAUGE', 'COMPONENT', '1 when the probe succeeded', 1),
  ('nginx.active_connections', 'Nginx active connections', 'MIDDLEWARE', 'count', 'GAUGE', 'COMPONENT', 'stub_status active connections', 1),
  ('nginx.reading', 'Nginx reading', 'MIDDLEWARE', 'count', 'GAUGE', 'COMPONENT', 'Connections reading headers', 1),
  ('nginx.writing', 'Nginx writing', 'MIDDLEWARE', 'count', 'GAUGE', 'COMPONENT', 'Connections writing responses', 1),
  ('nginx.waiting', 'Nginx waiting', 'MIDDLEWARE', 'count', 'GAUGE', 'COMPONENT', 'Keep-alive idle connections', 1),
  ('nginx.requests', 'Nginx requests', 'MIDDLEWARE', 'count', 'COUNTER', 'COMPONENT', 'Total handled requests', 1),
  ('mysql.uptime_sec', 'MySQL uptime', 'MIDDLEWARE', 's', 'GAUGE', 'COMPONENT', 'MySQL server uptime', 1),
  ('mysql.threads_connected', 'MySQL connections', 'MIDDLEWARE', 'count', 'GAUGE', 'COMPONENT', 'Currently open connections', 1),
  ('mysql.threads_running', 'MySQL running threads', 'MIDDLEWARE', 'count', 'GAUGE', 'COMPONENT', 'Threads actively running', 1),
  ('mysql.max_connections', 'MySQL max connections', 'MIDDLEWARE', 'count', 'GAUGE', 'COMPONENT', 'max_connections setting', 1),
  ('mysql.connection_usage_pct', 'MySQL connection usage', 'MIDDLEWARE', '%', 'GAUGE', 'COMPONENT', 'Connection pool saturation', 1),
  ('mysql.qps', 'MySQL QPS', 'MIDDLEWARE', 'q/s', 'GAUGE', 'COMPONENT', 'Queries per second since start', 1),
  ('mysql.slow_queries', 'MySQL slow queries', 'MIDDLEWARE', 'count', 'COUNTER', 'COMPONENT', 'Accumulated slow queries', 1),
  ('mysql.aborted_connects', 'MySQL aborted connects', 'MIDDLEWARE', 'count', 'COUNTER', 'COMPONENT', 'Failed connection attempts', 1),
  ('mysql.innodb_row_lock_waits', 'InnoDB lock waits', 'MIDDLEWARE', 'count', 'COUNTER', 'COMPONENT', 'Row lock waits', 1),
  ('mysql.buffer_pool_hit_pct', 'InnoDB buffer hit rate', 'MIDDLEWARE', '%', 'GAUGE', 'COMPONENT', 'Buffer pool read hit ratio', 1),
  ('mysql.buffer_pool_used_pct', 'InnoDB buffer used', 'MIDDLEWARE', '%', 'GAUGE', 'COMPONENT', 'Buffer pool utilisation', 1),
  ('mysql.slave_running', 'Replication running', 'MIDDLEWARE', '', 'GAUGE', 'COMPONENT', '1 when the replica IO thread runs', 1),
  ('redis.used_memory_mb', 'Redis used memory', 'MIDDLEWARE', 'MB', 'GAUGE', 'COMPONENT', 'Allocator used memory', 1),
  ('redis.used_memory_rss_mb', 'Redis RSS memory', 'MIDDLEWARE', 'MB', 'GAUGE', 'COMPONENT', 'Resident set size', 1),
  ('redis.connected_clients', 'Redis clients', 'MIDDLEWARE', 'count', 'GAUGE', 'COMPONENT', 'Connected clients', 1),
  ('redis.blocked_clients', 'Redis blocked clients', 'MIDDLEWARE', 'count', 'GAUGE', 'COMPONENT', 'Clients blocked on BLPOP', 1),
  ('redis.rejected_connections', 'Redis rejected connections', 'MIDDLEWARE', 'count', 'COUNTER', 'COMPONENT', 'Rejected connections', 1),
  ('redis.ops_per_sec', 'Redis ops', 'MIDDLEWARE', 'op/s', 'GAUGE', 'COMPONENT', 'Instantaneous operations per second', 1),
  ('redis.evicted_keys', 'Redis evicted keys', 'MIDDLEWARE', 'count', 'COUNTER', 'COMPONENT', 'Keys evicted by maxmemory', 1),
  ('redis.expired_keys', 'Redis expired keys', 'MIDDLEWARE', 'count', 'COUNTER', 'COMPONENT', 'Keys expired', 1),
  ('redis.uptime_sec', 'Redis uptime', 'MIDDLEWARE', 's', 'GAUGE', 'COMPONENT', 'Server uptime', 1),
  ('redis.hit_rate_pct', 'Redis hit rate', 'MIDDLEWARE', '%', 'GAUGE', 'COMPONENT', 'Cache hit ratio', 1),
  ('redis.memory_usage_pct', 'Redis memory usage', 'MIDDLEWARE', '%', 'GAUGE', 'COMPONENT', 'Used memory against maxmemory', 1),
  ('redis.role_master', 'Redis role', 'MIDDLEWARE', '', 'GAUGE', 'COMPONENT', '1 when the node is a master', 1),
  ('jvm.heap_used_mb', 'JVM heap used', 'JVM', 'MB', 'GAUGE', 'COMPONENT', 'Heap memory in use', 1),
  ('jvm.heap_max_mb', 'JVM heap max', 'JVM', 'MB', 'GAUGE', 'COMPONENT', 'Maximum heap size', 1),
  ('jvm.nonheap_used_mb', 'JVM non-heap used', 'JVM', 'MB', 'GAUGE', 'COMPONENT', 'Non-heap memory in use', 1),
  ('jvm.thread_count', 'JVM threads', 'JVM', 'count', 'GAUGE', 'COMPONENT', 'Live thread count', 1),
  ('jvm.class_count', 'JVM classes', 'JVM', 'count', 'GAUGE', 'COMPONENT', 'Loaded class count', 1),
  ('jvm.uptime_ms', 'JVM uptime', 'JVM', 'ms', 'GAUGE', 'COMPONENT', 'Runtime uptime', 1)
ON DUPLICATE KEY UPDATE name = VALUES(name);

INSERT INTO alert_rule (name, object_type, metric_key, rule_type, operator, threshold, duration_sec, level, expr, target_scope, enabled) VALUES
  ('Host CPU above 85% for 5 minutes', 'HOST', 'cpu.usage', 'THRESHOLD', '>', 85, 300, 'P2', NULL, 'importance:P1,P2', 1),
  ('Host memory above 90% for 5 minutes', 'HOST', 'mem.usage_pct', 'THRESHOLD', '>', 90, 300, 'P2', NULL, 'importance:P1,P2', 1),
  ('Host disk above 90%', 'HOST', 'disk.usage_pct', 'THRESHOLD', '>=', 90, 60, 'P2', NULL, NULL, 1),
  ('Host disk inode above 85%', 'HOST', 'disk.inode_usage_pct', 'THRESHOLD', '>', 85, 300, 'P3', NULL, NULL, 1),
  ('MySQL connection usage above 80%', 'COMPONENT', 'mysql.connection_usage_pct', 'THRESHOLD', '>', 80, 300, 'P2', NULL, 'compType:MYSQL', 1),
  ('MySQL replication stopped', 'COMPONENT', 'mysql.slave_running', 'THRESHOLD', '<', 1, 60, 'P1', NULL, 'compType:MYSQL', 1),
  ('Redis memory above 85%', 'COMPONENT', 'redis.memory_usage_pct', 'THRESHOLD', '>', 85, 300, 'P2', NULL, 'compType:REDIS', 1),
  ('Redis evicting keys', 'COMPONENT', 'redis.evicted_keys', 'THRESHOLD', '>', 0, 300, 'P3', NULL, 'compType:REDIS', 1),
  ('HTTP probe failed', 'COMPONENT', 'http.available', 'THRESHOLD', '<', 1, 60, 'P1', NULL, NULL, 1),
  ('HTTP latency above 2s', 'COMPONENT', 'http.response_ms', 'THRESHOLD', '>', 2000, 300, 'P3', NULL, NULL, 1),
  ('JVM heap above 90%', 'COMPONENT', 'jvm.heap_used_mb / jvm.heap_max_mb', 'EXPRESSION', '>', 0.9, 300, 'P2', 'jvm.heap_used_mb / jvm.heap_max_mb', 'compType:TOMCAT', 0),
  ('No metrics for 10 minutes', 'HOST', 'cpu.usage', 'NO_DATA', '=', 0, 600, 'P2', NULL, NULL, 1);

INSERT INTO lifecycle_entry (product_type, product, version, eol_date, eol_status, source_url, remark) VALUES
  ('OS', 'CentOS', '7', '2024-06-30 00:00:00', 'EOL', 'https://endoflife.date/centos', 'End of life, migrate to Rocky or Alma'),
  ('OS', 'CentOS', '8', '2021-12-31 00:00:00', 'EOL', 'https://endoflife.date/centos', 'Stream only'),
  ('OS', 'Red Hat Enterprise Linux', '7', '2024-06-30 00:00:00', 'EOL', 'https://endoflife.date/rhel', 'Extended life cycle support optional'),
  ('OS', 'Red Hat Enterprise Linux', '8', '2029-05-31 00:00:00', 'SUPPORTED', 'https://endoflife.date/rhel', NULL),
  ('OS', 'Red Hat Enterprise Linux', '9', '2032-05-31 00:00:00', 'SUPPORTED', 'https://endoflife.date/rhel', NULL),
  ('OS', 'Ubuntu', '20.04', '2025-05-31 00:00:00', 'EOL', 'https://endoflife.date/ubuntu', 'Standard support ended'),
  ('OS', 'Ubuntu', '22.04', '2027-04-30 00:00:00', 'SUPPORTED', 'https://endoflife.date/ubuntu', NULL),
  ('OS', 'Ubuntu', '24.04', '2029-04-30 00:00:00', 'SUPPORTED', 'https://endoflife.date/ubuntu', NULL),
  ('OS', 'Windows Server', '2012 R2', '2023-10-10 00:00:00', 'EOL', 'https://learn.microsoft.com/lifecycle', 'Extended support ended'),
  ('OS', 'Windows Server', '2016', '2027-01-12 00:00:00', 'SUPPORTED', 'https://learn.microsoft.com/lifecycle', NULL),
  ('OS', 'Windows Server', '2019', '2029-01-09 00:00:00', 'SUPPORTED', 'https://learn.microsoft.com/lifecycle', NULL),
  ('OS', 'Windows Server', '2022', '2031-10-14 00:00:00', 'SUPPORTED', 'https://learn.microsoft.com/lifecycle', NULL),
  ('MIDDLEWARE', 'MySQL', '5.7', '2023-10-31 00:00:00', 'EOL', 'https://endoflife.date/mysql', 'Upgrade to 8.0 or 8.4'),
  ('MIDDLEWARE', 'MySQL', '8.0', '2026-04-30 00:00:00', 'SUPPORTED', 'https://endoflife.date/mysql', NULL),
  ('MIDDLEWARE', 'Redis', '6.2', '2026-02-28 00:00:00', 'SUPPORTED', 'https://endoflife.date/redis', NULL),
  ('MIDDLEWARE', 'Redis', '7.2', '2027-06-30 00:00:00', 'SUPPORTED', 'https://endoflife.date/redis', NULL),
  ('MIDDLEWARE', 'Nginx', '1.24', '2026-04-30 00:00:00', 'SUPPORTED', 'https://endoflife.date/nginx', NULL),
  ('MIDDLEWARE', 'Tomcat', '9.0', '2027-03-31 00:00:00', 'SUPPORTED', 'https://endoflife.date/tomcat', NULL),
  ('MIDDLEWARE', 'Elasticsearch', '7.17', '2025-08-31 00:00:00', 'EOL', 'https://endoflife.date/elasticsearch', 'Upgrade to 8.x');

INSERT INTO report_template (name, type, params, enabled) VALUES
  ('Host inventory', 'HOST', '{"dataset":"HOST","format":"XLSX"}', 1),
  ('Component inventory', 'COMPONENT', '{"dataset":"COMPONENT","format":"XLSX"}', 1),
  ('Alert summary', 'ALERT', '{"dataset":"ALERT","format":"XLSX"}', 1),
  ('OS version and EOL', 'OS_VERSION', '{"dataset":"OS_VERSION","format":"CSV"}', 1)
ON DUPLICATE KEY UPDATE name = VALUES(name);

INSERT INTO dashboard (name, owner_id, shared, layout, panels) VALUES
  ('Operations overview', 1, 1, '{"cols":12,"rowHeight":120}',
   '[{"id":"p1","type":"stat","title":"Hosts online","span":3,"query":{"kind":"overview","field":"hosts.online"}},{"id":"p2","type":"stat","title":"Active alerts","span":3,"query":{"kind":"overview","field":"alerts.active"}},{"id":"p3","type":"stat","title":"Components running","span":3,"query":{"kind":"overview","field":"components.running"}},{"id":"p4","type":"stat","title":"Collection tasks","span":3,"query":{"kind":"overview","field":"collection.tasks"}},{"id":"p5","type":"line","title":"Top hosts by CPU","span":12,"query":{"kind":"overview","field":"topHosts"}}]')
ON DUPLICATE KEY UPDATE name = VALUES(name);