package com.gien.monitor.collect.plugin;

import com.gien.monitor.collect.spi.CollectContext;
import com.gien.monitor.collect.spi.CollectResult;
import com.gien.monitor.collect.spi.CollectorPlugin;
import com.gien.monitor.common.metric.MetricPoint;
import lombok.extern.slf4j.Slf4j;
import org.snmp4j.CommunityTarget;
import org.snmp4j.PDU;
import org.snmp4j.Snmp;
import org.snmp4j.TransportMapping;
import org.snmp4j.event.ResponseEvent;
import org.snmp4j.mp.SnmpConstants;
import org.snmp4j.smi.Integer32;
import org.snmp4j.smi.OID;
import org.snmp4j.smi.OctetString;
import org.snmp4j.smi.UdpAddress;
import org.snmp4j.smi.VariableBinding;
import org.snmp4j.transport.DefaultUdpTransportMapping;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * SNMP v2c collector. The OID to metric-key mapping is declared on the task as
 * "oid:metricKey,oid:metricKey".
 */
@Slf4j
@Component
public class SnmpPlugin implements CollectorPlugin {

    private static final String DEFAULT_OIDS = String.join(",",
            "1.3.6.1.2.1.1.3.0:snmp.uptime_ticks",
            "1.3.6.1.4.1.2021.10.1.3.1:snmp.load1",
            "1.3.6.1.4.1.2021.4.6.0:snmp.mem_avail_kb",
            "1.3.6.1.4.1.2021.4.5.0:snmp.mem_total_kb",
            "1.3.6.1.4.1.2021.4.14.0:snmp.mem_buffer_kb",
            "1.3.6.1.4.1.2021.4.15.0:snmp.mem_cached_kb");

    @Override
    public String code() {
        return "snmp";
    }

    @Override
    public String name() {
        return "SNMP v2c Collector";
    }

    @Override
    public String targetType() {
        return "SNMP";
    }

    @Override
    public boolean testConnection(CollectContext context) {
        try {
            return !get(context, List.of("1.3.6.1.2.1.1.3.0")).isEmpty();
        } catch (Exception ex) {
            return false;
        }
    }

    @Override
    public CollectResult collect(CollectContext context) {
        long started = System.currentTimeMillis();
        try {
            Map<String, String> mapping = parseMapping(context.param("oids", DEFAULT_OIDS));
            List<String> oids = new ArrayList<>(mapping.keySet());
            Map<String, String> values = get(context, oids);
            List<MetricPoint> points = new ArrayList<>();
            PluginSupport.Builder builder = PluginSupport.builder("COMPONENT", PluginSupport.objectId(context));
            for (Map.Entry<String, String> entry : mapping.entrySet()) {
                String raw = values.get(entry.getKey());
                if (raw == null) {
                    continue;
                }
                builder.add(entry.getValue(), PluginSupport.parseDouble(raw));
            }
            points.addAll(builder.build());
            return CollectResult.ok(points, System.currentTimeMillis() - started);
        } catch (Exception ex) {
            return CollectResult.fail("E4401", "snmp collection failed: " + ex.getMessage(),
                    System.currentTimeMillis() - started);
        }
    }

    private Map<String, String> parseMapping(String spec) {
        Map<String, String> mapping = new LinkedHashMap<>();
        for (String part : spec.split(",")) {
            String[] pair = part.trim().split(":");
            if (pair.length == 2) {
                mapping.put(pair[0].trim(), pair[1].trim());
            }
        }
        return mapping;
    }

    private Map<String, String> get(CollectContext context, List<String> oids) throws Exception {
        int port = context.getPort() == null ? 161 : context.getPort();
        String community = context.secret("community");
        if (community == null) {
            community = "public";
        }
        TransportMapping<?> transport = new DefaultUdpTransportMapping();
        Snmp snmp = new Snmp(transport);
        transport.listen();
        try {
            CommunityTarget<UdpAddress> target = new CommunityTarget<>();
            target.setCommunity(new OctetString(community));
            target.setAddress(new UdpAddress(context.getTarget() + "/" + port));
            target.setRetries(1);
            target.setTimeout(context.getTimeoutMs() == null ? 3000 : context.getTimeoutMs());
            target.setVersion(SnmpConstants.version2c);
            PDU pdu = new PDU();
            pdu.setType(PDU.GET);
            for (String oid : oids) {
                pdu.add(new VariableBinding(new OID(oid)));
            }
            pdu.setRequestID(new Integer32(0));
            ResponseEvent<?> event = snmp.send(pdu, target);
            Map<String, String> result = new LinkedHashMap<>();
            if (event != null && event.getResponse() != null) {
                for (VariableBinding binding : event.getResponse().getVariableBindings()) {
                    result.put(binding.getOid().toString(), binding.getVariable().toString());
                }
            }
            return result;
        } finally {
            snmp.close();
        }
    }
}