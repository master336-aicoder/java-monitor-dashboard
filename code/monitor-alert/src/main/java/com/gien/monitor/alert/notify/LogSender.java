package com.gien.monitor.alert.notify;

import com.gien.monitor.dao.entity.AlertEvent;
import com.gien.monitor.dao.entity.NotifyChannel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class LogSender implements ChannelSender {

    @Override
    public String type() {
        return "LOG";
    }

    @Override
    public void send(NotifyChannel channel, AlertEvent event, String subject, String content) {
        log.info("[ALERT-NOTIFY] channel={} subject={} content={}", channel.getName(), subject, content);
    }
}