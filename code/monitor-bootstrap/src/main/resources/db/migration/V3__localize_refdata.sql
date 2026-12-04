-- Localize reference data labels/descriptions to Chinese (idempotent).

UPDATE sys_dict SET item_label = 'P1 紧急' WHERE dict_code = 'alert_level' AND item_value = 'P1';
UPDATE sys_dict SET item_label = 'P2 重要' WHERE dict_code = 'alert_level' AND item_value = 'P2';
UPDATE sys_dict SET item_label = 'P3 次要' WHERE dict_code = 'alert_level' AND item_value = 'P3';
UPDATE sys_dict SET item_label = 'P4 提示' WHERE dict_code = 'alert_level' AND item_value = 'P4';

UPDATE sys_dict SET item_label = '待触发' WHERE dict_code = 'alert_status' AND item_value = 'PENDING';
UPDATE sys_dict SET item_label = '告警中' WHERE dict_code = 'alert_status' AND item_value = 'FIRING';
UPDATE sys_dict SET item_label = '已确认' WHERE dict_code = 'alert_status' AND item_value = 'ACK';
UPDATE sys_dict SET item_label = '已恢复' WHERE dict_code = 'alert_status' AND item_value = 'RESOLVED';
UPDATE sys_dict SET item_label = '已关闭' WHERE dict_code = 'alert_status' AND item_value = 'CLOSED';

UPDATE sys_dict SET item_label = 'Agent 采集' WHERE dict_code = 'collect_mode' AND item_value = 'AGENT';
UPDATE sys_dict SET item_label = '无代理采集' WHERE dict_code = 'collect_mode' AND item_value = 'AGENTLESS';

UPDATE sys_dict SET item_label = '其他' WHERE dict_code = 'comp_type' AND item_value = 'OTHER';

UPDATE sys_dict SET item_label = '生产' WHERE dict_code = 'env' AND item_value = 'PROD';
UPDATE sys_dict SET item_label = '验收' WHERE dict_code = 'env' AND item_value = 'UAT';
UPDATE sys_dict SET item_label = '集成测试' WHERE dict_code = 'env' AND item_value = 'SIT';
UPDATE sys_dict SET item_label = '开发' WHERE dict_code = 'env' AND item_value = 'DEV';

UPDATE sys_dict SET item_label = '在线' WHERE dict_code = 'host_status' AND item_value = 'ONLINE';
UPDATE sys_dict SET item_label = '离线' WHERE dict_code = 'host_status' AND item_value = 'OFFLINE';
UPDATE sys_dict SET item_label = '未知' WHERE dict_code = 'host_status' AND item_value = 'UNKNOWN';

UPDATE sys_dict SET item_label = '核心' WHERE dict_code = 'importance' AND item_value = 'P1';
UPDATE sys_dict SET item_label = '重要' WHERE dict_code = 'importance' AND item_value = 'P2';
UPDATE sys_dict SET item_label = '一般' WHERE dict_code = 'importance' AND item_value = 'P3';
UPDATE sys_dict SET item_label = '低' WHERE dict_code = 'importance' AND item_value = 'P4';

UPDATE sys_dict SET item_label = '阈值' WHERE dict_code = 'rule_type' AND item_value = 'THRESHOLD';
UPDATE sys_dict SET item_label = '基线偏离' WHERE dict_code = 'rule_type' AND item_value = 'BASELINE';
UPDATE sys_dict SET item_label = '表达式' WHERE dict_code = 'rule_type' AND item_value = 'EXPRESSION';
UPDATE sys_dict SET item_label = '无数据' WHERE dict_code = 'rule_type' AND item_value = 'NO_DATA';

UPDATE sys_config SET remark = 'Agent 离线判定阈值（秒）' WHERE cfg_key = 'agent.heartbeat.timeout';
UPDATE sys_config SET remark = '全局通知开关' WHERE cfg_key = 'alert.notify.enabled';
UPDATE sys_config SET remark = '默认告警静默窗口（秒）' WHERE cfg_key = 'alert.silence.window';
UPDATE sys_config SET remark = '默认采集间隔（秒）' WHERE cfg_key = 'collect.default.interval';
UPDATE sys_config SET remark = '原始指标保留天数' WHERE cfg_key = 'metric.retention.raw';
UPDATE sys_config SET remark = '报表输出目录' WHERE cfg_key = 'report.output.dir';