package com.gien.monitor.report;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.gien.monitor.dao.entity.AlertEvent;
import com.gien.monitor.dao.entity.Component;
import com.gien.monitor.dao.entity.Host;
import com.gien.monitor.dao.entity.OsVersionInfo;
import com.gien.monitor.dao.mapper.AlertEventMapper;
import com.gien.monitor.dao.mapper.ComponentMapper;
import com.gien.monitor.dao.mapper.HostMapper;
import com.gien.monitor.dao.mapper.OsVersionInfoMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds the tabular dataset for a report template. Supported datasets: HOST, COMPONENT,
 * ALERT, OS_VERSION.
 */
@Service
@RequiredArgsConstructor
public class ReportDataProvider {

    private final HostMapper hostMapper;
    private final ComponentMapper componentMapper;
    private final AlertEventMapper alertEventMapper;
    private final OsVersionInfoMapper osVersionInfoMapper;

    public ReportTable build(String dataset) {
        String name = dataset == null ? "HOST" : dataset.toUpperCase();
        return switch (name) {
            case "COMPONENT" -> components();
            case "ALERT" -> alerts();
            case "OS_VERSION" -> osVersions();
            default -> hosts();
        };
    }

    private ReportTable hosts() {
        List<String> headers = List.of("ID", "Hostname", "IP", "OS Type", "OS Name", "OS Version",
                "Cores", "Memory(MB)", "Disk(GB)", "Env", "Biz System", "Status", "Owner", "Last Heartbeat");
        List<List<Object>> rows = new ArrayList<>();
        for (Host host : hostMapper.selectList(new LambdaQueryWrapper<Host>().eq(Host::getDeleted, 0))) {
            rows.add(List.of(n(host.getId()), n(host.getHostname()), n(host.getIp()), n(host.getOsType()),
                    n(host.getOsName()), n(host.getOsVersion()), n(host.getCpuCores()), n(host.getMemTotalMb()),
                    n(host.getDiskTotalGb()), n(host.getEnv()), n(host.getBizSystem()), n(host.getStatus()),
                    n(host.getOwner()), n(host.getLastHeartbeatAt())));
        }
        return new ReportTable("Host Inventory", headers, rows);
    }

    private ReportTable components() {
        List<String> headers = List.of("ID", "Name", "Type", "Version", "Host ID", "Port", "Status", "Env", "Last Check");
        List<List<Object>> rows = new ArrayList<>();
        for (Component component : componentMapper.selectList(new LambdaQueryWrapper<>())) {
            rows.add(List.of(n(component.getId()), n(component.getName()), n(component.getCompType()),
                    n(component.getVersion()), n(component.getHostId()), n(component.getPort()),
                    n(component.getStatus()), n(component.getEnv()), n(component.getLastCheckAt())));
        }
        return new ReportTable("Middleware Inventory", headers, rows);
    }

    private ReportTable alerts() {
        List<String> headers = List.of("ID", "Rule", "Level", "Object", "Metric", "Value", "Status",
                "First At", "Last At", "Close At");
        List<List<Object>> rows = new ArrayList<>();
        for (AlertEvent event : alertEventMapper.selectList(new LambdaQueryWrapper<AlertEvent>()
                .orderByDesc(AlertEvent::getLastAt).last("limit 5000"))) {
            rows.add(List.of(n(event.getId()), n(event.getRuleName()), n(event.getLevel()), n(event.getObjectName()),
                    n(event.getMetricKey()), n(event.getValue()), n(event.getStatus()), n(event.getFirstAt()),
                    n(event.getLastAt()), n(event.getCloseAt())));
        }
        return new ReportTable("Alert Events", headers, rows);
    }

    private ReportTable osVersions() {
        List<String> headers = List.of("OS Type", "OS Name", "Version", "Build", "EOL Date", "Support Status", "Collected At");
        List<List<Object>> rows = new ArrayList<>();
        for (OsVersionInfo info : osVersionInfoMapper.selectList(new LambdaQueryWrapper<>())) {
            rows.add(List.of(n(info.getOsType()), n(info.getOsName()), n(info.getOsVersion()), n(info.getBuildNo()),
                    n(info.getEolDate()), n(info.getSupportStatus()), n(info.getCollectedAt())));
        }
        return new ReportTable("OS Version Lifecycle", headers, rows);
    }

    private Object n(Object value) {
        return value == null ? "" : value;
    }

    public record ReportTable(String title, List<String> headers, List<List<Object>> rows) {
    }
}