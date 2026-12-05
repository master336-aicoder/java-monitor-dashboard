package com.gien.monitor.alert.notify;

import com.gien.monitor.alert.event.AlertEventService;
import com.gien.monitor.dao.entity.AlertEvent;
import com.gien.monitor.dao.entity.AlertNotifyLog;
import com.gien.monitor.dao.entity.NotifyChannel;
import com.gien.monitor.dao.entity.NotifyPolicy;
import com.gien.monitor.dao.mapper.AlertNotifyLogMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Slf4j
@Component
public class NotifyDispatcher {

    private final NotifyChannelService channelService;
    private final AlertNotifyLogMapper notifyLogMapper;
    private final List<ChannelSender> senders;
    private final InboxService inboxService;
    private final AlertEventService eventService;

    public NotifyDispatcher(NotifyChannelService channelService, AlertNotifyLogMapper notifyLogMapper,
                            List<ChannelSender> senders, InboxService inboxService,
                            AlertEventService eventService) {
        this.channelService = channelService;
        this.notifyLogMapper = notifyLogMapper;
        this.senders = senders;
        this.inboxService = inboxService;
        this.eventService = eventService;
    }

    @Async("alertNotifyExecutor")
    public void dispatch(AlertEvent event) {
        String subject = buildSubject(event);
        String content = buildContent(event);
        // The in-app inbox is the guaranteed delivery path: it does not depend on any channel.
        try {
            inboxService.pushAlert(event, subject, content);
            eventService.record(event.getId(), AlertEventService.ACTION_NOTIFY, "站内通知已投递", "SYSTEM");
        } catch (Exception ex) {
            log.warn("inbox push for event {} failed: {}", event.getId(), ex.getMessage());
        }
        List<NotifyChannel> channels = resolveChannels(event);
        if (channels.isEmpty()) {
            log.debug("no notify channel matched for event {}", event.getId());
            return;
        }
        for (NotifyChannel channel : channels) {
            long start = System.currentTimeMillis();
            AlertNotifyLog notifyLog = new AlertNotifyLog();
            notifyLog.setEventId(event.getId());
            notifyLog.setChannelId(channel.getId());
            notifyLog.setChannelType(channel.getType());
            notifyLog.setTarget(channel.getName());
            notifyLog.setCreatedAt(LocalDateTime.now());
            try {
                ChannelSender sender = senderFor(channel.getType());
                if (sender == null) {
                    throw new IllegalStateException("no sender for channel type " + channel.getType());
                }
                sender.send(channel, event, subject, content);
                notifyLog.setStatus("SUCCESS");
            } catch (Exception ex) {
                notifyLog.setStatus("FAILED");
                notifyLog.setError(truncate(ex.getMessage(), 480));
                log.warn("notify event {} via {} failed: {}", event.getId(), channel.getName(), ex.getMessage());
            } finally {
                notifyLog.setCostMs((int) (System.currentTimeMillis() - start));
                notifyLogMapper.insert(notifyLog);
            }
        }
    }

    private ChannelSender senderFor(String type) {
        for (ChannelSender sender : senders) {
            if (sender.type().equalsIgnoreCase(type)) {
                return sender;
            }
        }
        return null;
    }

    private List<NotifyChannel> resolveChannels(AlertEvent event) {
        List<NotifyChannel> enabled = channelService.listEnabledChannels();
        List<NotifyPolicy> policies = channelService.listPolicies();
        Set<Long> allowed = new HashSet<>();
        boolean policyMatched = false;
        for (NotifyPolicy policy : policies) {
            if (policy.getEnabled() != null && policy.getEnabled() == 0) {
                continue;
            }
            if (policy.getLevel() != null && !policy.getLevel().isBlank() && !"*".equals(policy.getLevel())
                    && !policy.getLevel().contains(event.getLevel())) {
                continue;
            }
            policyMatched = true;
            if (policy.getChannelIds() != null) {
                for (String id : policy.getChannelIds().split(",")) {
                    if (!id.isBlank()) {
                        try {
                            allowed.add(Long.parseLong(id.trim()));
                        } catch (NumberFormatException ignored) {
                            // skip malformed id
                        }
                    }
                }
            }
        }
        List<NotifyChannel> result = new ArrayList<>();
        for (NotifyChannel channel : enabled) {
            if (!policyMatched || allowed.isEmpty() || allowed.contains(channel.getId())) {
                result.add(channel);
            }
        }
        return result;
    }

    private String buildSubject(AlertEvent event) {
        return "[" + event.getLevel() + "][" + event.getStatus() + "] " + event.getRuleName()
                + " - " + event.getObjectName();
    }

    private String buildContent(AlertEvent event) {
        return "Level: " + event.getLevel()
                + "\nObject: " + event.getObjectName() + " (" + event.getObjectType() + "/" + event.getObjectId() + ")"
                + "\nMetric: " + event.getMetricKey()
                + "\nValue: " + event.getValue() + " threshold: " + event.getThreshold()
                + "\nFirst at: " + event.getFirstAt()
                + "\nLast at: " + event.getLastAt();
    }

    private String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}