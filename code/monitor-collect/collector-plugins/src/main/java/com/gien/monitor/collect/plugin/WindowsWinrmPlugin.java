package com.gien.monitor.collect.plugin;

import com.gien.monitor.collect.spi.CollectContext;
import com.gien.monitor.collect.spi.CollectResult;
import com.gien.monitor.collect.spi.CollectorPlugin;
import com.gien.monitor.common.metric.MetricPoint;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Agentless Windows collection over WinRM (WS-Management) using HTTP Basic authentication.
 * The target must allow Basic authentication on WinRM, otherwise the agent based collection should
 * be used instead.
 */
@Slf4j
@Component
public class WindowsWinrmPlugin implements CollectorPlugin {

    private static final String NS_W = "http://schemas.dmtf.org/wbem/wsman/1/wsman.xsd";
    private static final String NS_A = "http://schemas.xmlsoap.org/ws/2004/08/addressing";

    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    @Override
    public String code() {
        return "winrm";
    }

    @Override
    public String name() {
        return "Windows WinRM Collector";
    }

    @Override
    public String targetType() {
        return "WINDOWS";
    }

    @Override
    public boolean testConnection(CollectContext context) {
        try {
            return !query(context, "Win32_OperatingSystem").isEmpty();
        } catch (Exception ex) {
            return false;
        }
    }

    @Override
    public CollectResult collect(CollectContext context) {
        long started = System.currentTimeMillis();
        try {
            Map<String, String> os = query(context, "Win32_OperatingSystem");
            Map<String, String> cpu = query(context, "Win32_Processor");
            if (os.isEmpty()) {
                return CollectResult.fail("E4601", "empty winrm response", 0);
            }
            PluginSupport.Builder builder = PluginSupport.builder("HOST", PluginSupport.objectId(context));
            double totalKb = num(os.get("TotalVisibleMemorySize"));
            double freeKb = num(os.get("FreePhysicalMemory"));
            builder.add("mem.total_mb", totalKb / 1024.0);
            builder.add("mem.used_mb", (totalKb - freeKb) / 1024.0);
            if (totalKb > 0) {
                builder.add("mem.usage_pct", (totalKb - freeKb) / totalKb * 100.0);
            }
            builder.add("cpu.load1", num(cpu.get("LoadPercentage")));
            builder.add("cpu.usage", num(cpu.get("LoadPercentage")));
            builder.add("cpu.cores", num(cpu.get("NumberOfLogicalProcessors")));
            builder.add("os.uptime_sec", num(os.get("SystemUpTime")));
            List<MetricPoint> points = new ArrayList<>(builder.build());
            return CollectResult.ok(points, System.currentTimeMillis() - started);
        } catch (Exception ex) {
            return CollectResult.fail("E4602", "winrm collection failed: " + ex.getMessage(),
                    System.currentTimeMillis() - started);
        }
    }

    private double num(String value) {
        Double parsed = PluginSupport.parseDouble(value);
        return parsed == null ? 0 : parsed;
    }

    private Map<String, String> query(CollectContext context, String resource) throws Exception {
        String user = context.secret("username");
        String password = context.secret("password");
        if (user == null) {
            throw new IllegalStateException("winrm requires username");
        }
        int port = context.getPort() == null ? 5985 : context.getPort();
        String endpoint = "http://" + context.getTarget() + ":" + port + "/wsman";
        String body = envelope(endpoint, resource);
        String credentials = Base64.getEncoder()
                .encodeToString((user + ":" + (password == null ? "" : password)).getBytes(StandardCharsets.UTF_8));
        HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint))
                .timeout(Duration.ofMillis(context.getTimeoutMs() == null ? 8000 : context.getTimeoutMs()))
                .header("Content-Type", "application/soap+xml;charset=UTF-8")
                .header("Authorization", "Basic " + credentials)
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new IllegalStateException("winrm http status " + response.statusCode());
        }
        return parseProperties(response.body());
    }

    private String envelope(String endpoint, String resource) {
        StringBuilder builder = new StringBuilder();
        builder.append("<s:Envelope xmlns:s=\"http://www.w3.org/2003/05/soap-envelope\"")
                .append(" xmlns:a=\"").append(NS_A).append('"')
                .append(" xmlns:w=\"").append(NS_W).append("\">")
                .append("<s:Header>")
                .append("<a:To>").append(endpoint).append("</a:To>")
                .append("<w:ResourceURI s:mustUnderstand=\"true\">")
                .append("http://schemas.microsoft.com/wbem/wsman/1/wmi/root/cimv2/").append(resource)
                .append("</w:ResourceURI>")
                .append("<a:ReplyTo><a:Address s:mustUnderstand=\"true\">")
                .append("http://schemas.xmlsoap.org/ws/2004/08/addressing/role/anonymous")
                .append("</a:Address></a:ReplyTo>")
                .append("<a:Action s:mustUnderstand=\"true\">")
                .append("http://schemas.xmlsoap.org/ws/2004/09/transfer/Get</a:Action>")
                .append("<w:MaxEnvelopeSize s:mustUnderstand=\"true\">153600</w:MaxEnvelopeSize>")
                .append("<a:MessageID>uuid:").append(UUID.randomUUID()).append("</a:MessageID>")
                .append("<w:Locale xml:lang=\"en-US\" s:mustUnderstand=\"false\"/>")
                .append("<w:SelectorSet/>")
                .append("<w:OperationTimeout>PT20S</w:OperationTimeout>")
                .append("</s:Header><s:Body/></s:Envelope>");
        return builder.toString();
    }

    private Map<String, String> parseProperties(String xml) {
        Map<String, String> properties = new HashMap<>();
        Matcher matcher = Pattern.compile("<p:([A-Za-z0-9_]+)(?:\\s[^>]*)?>([^<]*)</p:\\1>").matcher(xml);
        while (matcher.find()) {
            properties.putIfAbsent(matcher.group(1), matcher.group(2));
        }
        return properties;
    }
}