package com.gien.monitor.alert.notify;

import com.gien.monitor.dao.entity.AlertEvent;
import com.gien.monitor.dao.entity.NotifyChannel;

public interface ChannelSender {

    String type();

    void send(NotifyChannel channel, AlertEvent event, String subject, String content) throws Exception;
}