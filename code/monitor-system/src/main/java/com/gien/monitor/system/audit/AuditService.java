package com.gien.monitor.system.audit;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gien.monitor.common.api.PageResult;
import com.gien.monitor.dao.entity.AuditLog;
import com.gien.monitor.dao.mapper.AuditLogMapper;
import com.gien.monitor.domain.support.PageQuery;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditLogMapper auditLogMapper;

    public void record(Long userId, String username, String action, String resource, String resourceId,
                       String detail, String ip, String result) {
        AuditLog entry = new AuditLog();
        entry.setUserId(userId);
        entry.setUsername(username);
        entry.setAction(action);
        entry.setResource(resource);
        entry.setResourceId(resourceId);
        entry.setDetail(detail);
        entry.setIp(ip);
        entry.setResult(result);
        entry.setCreatedAt(LocalDateTime.now());
        try {
            auditLogMapper.insert(entry);
        } catch (Exception ex) {
            log.warn("persist audit log failed: {}", ex.getMessage());
        }
    }

    public PageResult<AuditLog> page(PageQuery query, String action) {
        return page(query, action, null, null);
    }

    /**
     * @param action   optional action filter, e.g. LOGIN
     * @param username optional exact username filter (used for a single user's login history)
     * @param result   optional result filter, SUCCESS or FAILED
     */
    public PageResult<AuditLog> page(PageQuery query, String action, String username, String result) {
        LambdaQueryWrapper<AuditLog> wrapper = new LambdaQueryWrapper<AuditLog>()
                .eq(StringUtils.hasText(action), AuditLog::getAction, action)
                .eq(StringUtils.hasText(username), AuditLog::getUsername, username)
                .eq(StringUtils.hasText(result), AuditLog::getResult, result)
                .and(StringUtils.hasText(query.getKeyword()), w -> w
                        .like(AuditLog::getUsername, query.getKeyword())
                        .or().like(AuditLog::getResource, query.getKeyword()))
                .orderByDesc(AuditLog::getId);
        Page<AuditLog> page = auditLogMapper.selectPage(new Page<>(query.safePage(), query.safeSize()), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize());
    }
}