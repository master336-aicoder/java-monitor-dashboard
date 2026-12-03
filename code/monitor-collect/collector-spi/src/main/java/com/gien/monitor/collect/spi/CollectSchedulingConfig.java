package com.gien.monitor.collect.spi;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

@Configuration
public class CollectSchedulingConfig {

    @Bean(name = "collectTaskScheduler", destroyMethod = "shutdown")
    public ThreadPoolTaskScheduler collectTaskScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(6);
        scheduler.setThreadNamePrefix("collect-");
        scheduler.setWaitForTasksToCompleteOnShutdown(true);
        scheduler.setAwaitTerminationSeconds(15);
        scheduler.setErrorHandler(throwable ->
                org.slf4j.LoggerFactory.getLogger(CollectSchedulingConfig.class)
                        .error("collection job error", throwable));
        return scheduler;
    }
}