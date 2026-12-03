package com.gien.monitor.collect.spi;

/**
 * Contract implemented by every collection plugin. Plugins are stateless Spring beans registered
 * through {@link PluginRegistry}.
 */
public interface CollectorPlugin {

    /** Stable plugin code, also stored on the collection task. */
    String code();

    String name();

    /** Target type handled by the plugin, e.g. LINUX, WINDOWS, SNMP, MYSQL, REDIS, HTTP, JMX. */
    String targetType();

    /** Quick reachability/credential check used by the "test connection" action. */
    boolean testConnection(CollectContext context);

    CollectResult collect(CollectContext context);
}