package com.gien.monitor.alert.notify;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gien.monitor.common.api.PageResult;
import com.gien.monitor.common.exception.BizException;
import com.gien.monitor.common.exception.ErrorCode;
import com.gien.monitor.dao.entity.AlertEvent;
import com.gien.monitor.dao.entity.NotifyMessage;
import com.gien.monitor.dao.entity.NotifyRead;
import com.gien.monitor.dao.mapper.NotifyMessageMapper;
import com.gien.monitor.dao.mapper.NotifyReadMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * In-app inbox. Every dispatched alert lands here so the closed loop works without an external
 * channel; the read state is per user, the message itself is broadcast.
 */
@Service
@RequiredArgsConstructor
public class InboxService {

    private final NotifyMessageMapper messageMapper;
    private final NotifyReadMapper readMapper;

    /** One inbox row together with the read state of the requesting user. */
    public record InboxItem(Long id, String title, String content, String level, String bizType,
                            Long eventId, LocalDateTime createdAt, boolean read) {
    }

    @Transactional
    public NotifyMessage push(String title, String content, String level, String bizType, Long eventId) {
        NotifyMessage message = new NotifyMessage();
        message.setTitle(truncate(title, 255));
        message.setContent(truncate(content, 2000));
        message.setLevel(level);
        message.setBizType(bizType == null ? "SYSTEM" : bizType);
        message.setEventId(eventId);
        message.setCreatedAt(LocalDateTime.now());
        messageMapper.insert(message);
        return message;
    }

    @Transactional
    public NotifyMessage pushAlert(AlertEvent event, String title, String content) {
        return push(title, content, event.getLevel(), "ALERT", event.getId());
    }

    public PageResult<InboxItem> page(Long userId, int page, int size, Boolean unreadOnly) {
        LambdaQueryWrapper<NotifyMessage> wrapper = new LambdaQueryWrapper<NotifyMessage>()
                .and(w -> w.isNull(NotifyMessage::getUserId).or().eq(NotifyMessage::getUserId, userId))
                .orderByDesc(NotifyMessage::getId);
        Page<NotifyMessage> result = messageMapper.selectPage(new Page<>(Math.max(page, 1), Math.min(size, 200)), wrapper);
        List<NotifyMessage> records = result.getRecords();
        Set<Long> readIds = readIds(userId, records);
        List<InboxItem> items = new ArrayList<>();
        for (NotifyMessage message : records) {
            boolean read = readIds.contains(message.getId());
            if (Boolean.TRUE.equals(unreadOnly) && read) {
                continue;
            }
            items.add(new InboxItem(message.getId(), message.getTitle(), message.getContent(), message.getLevel(),
                    message.getBizType(), message.getEventId(), message.getCreatedAt(), read));
        }
        return PageResult.of(items, result.getTotal(), result.getCurrent(), result.getSize());
    }

    public long unreadCount(Long userId) {
        Long total = messageMapper.selectCount(new LambdaQueryWrapper<NotifyMessage>()
                .and(w -> w.isNull(NotifyMessage::getUserId).or().eq(NotifyMessage::getUserId, userId)));
        if (total == null || total == 0L) {
            return 0L;
        }
        Long read = readMapper.selectCount(new LambdaQueryWrapper<NotifyRead>()
                .eq(NotifyRead::getUserId, userId));
        return Math.max(total - (read == null ? 0L : read), 0L);
    }

    @Transactional
    public void markRead(Long userId, Long messageId) {
        NotifyMessage message = messageMapper.selectById(messageId);
        if (message == null) {
            throw BizException.of(ErrorCode.A4006);
        }
        if (message.getUserId() != null && !message.getUserId().equals(userId)) {
            throw BizException.of(ErrorCode.A0003);
        }
        mark(userId, messageId);
    }

    @Transactional
    public int markAllRead(Long userId) {
        List<NotifyMessage> unread = messageMapper.selectList(new LambdaQueryWrapper<NotifyMessage>()
                .and(w -> w.isNull(NotifyMessage::getUserId).or().eq(NotifyMessage::getUserId, userId))
                .orderByDesc(NotifyMessage::getId)
                .last("limit 500"));
        Set<Long> readIds = readIds(userId, unread);
        int count = 0;
        for (NotifyMessage message : unread) {
            if (!readIds.contains(message.getId())) {
                mark(userId, message.getId());
                count++;
            }
        }
        return count;
    }

    private void mark(Long userId, Long messageId) {
        NotifyRead row = new NotifyRead();
        row.setUserId(userId);
        row.setMessageId(messageId);
        row.setCreatedAt(LocalDateTime.now());
        try {
            readMapper.insert(row);
        } catch (DuplicateKeyException ignored) {
            // already read
        }
    }

    private Set<Long> readIds(Long userId, List<NotifyMessage> messages) {
        Set<Long> ids = new HashSet<>();
        if (messages == null || messages.isEmpty()) {
            return ids;
        }
        List<Long> messageIds = messages.stream().map(NotifyMessage::getId).toList();
        for (NotifyRead read : readMapper.selectList(new LambdaQueryWrapper<NotifyRead>()
                .eq(NotifyRead::getUserId, userId)
                .in(NotifyRead::getMessageId, messageIds))) {
            ids.add(read.getMessageId());
        }
        return ids;
    }

    private String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}