package com.gien.monitor.report;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.gien.monitor.common.exception.BizException;
import com.gien.monitor.common.exception.ErrorCode;
import com.gien.monitor.dao.entity.ReportSubscription;
import com.gien.monitor.dao.entity.ReportTask;
import com.gien.monitor.dao.mapper.ReportSubscriptionMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReportSubscriptionService {

    private final ReportSubscriptionMapper subscriptionMapper;
    private final ReportTaskService taskService;

    public List<ReportSubscription> list() {
        return subscriptionMapper.selectList(new LambdaQueryWrapper<ReportSubscription>()
                .orderByAsc(ReportSubscription::getId));
    }

    public ReportSubscription get(Long id) {
        ReportSubscription subscription = subscriptionMapper.selectById(id);
        if (subscription == null) {
            throw BizException.of(ErrorCode.A0004, "report subscription not found");
        }
        return subscription;
    }

    @Transactional
    public ReportSubscription save(ReportSubscription subscription) {
        if (subscription.getId() == null) {
            subscriptionMapper.insert(subscription);
        } else {
            subscriptionMapper.updateById(subscription);
        }
        return subscription;
    }

    @Transactional
    public void delete(Long id) {
        subscriptionMapper.deleteById(id);
    }

    @Scheduled(cron = "0 0 * * * ?")
    public void dispatchHourly() {
        List<ReportSubscription> subscriptions = subscriptionMapper.selectList(
                new LambdaQueryWrapper<ReportSubscription>().eq(ReportSubscription::getEnabled, 1));
        for (ReportSubscription subscription : subscriptions) {
            if (!dueNow(subscription)) {
                continue;
            }
            ReportTask task = new ReportTask();
            task.setTemplateId(subscription.getTemplateId());
            task.setName(subscription.getName() + "-" + LocalDateTime.now());
            task.setParams(subscription.getReceivers());
            ReportTask created = taskService.create(task);
            taskService.generateAsync(created.getId());
            subscription.setLastRunAt(LocalDateTime.now());
            subscriptionMapper.updateById(subscription);
        }
    }

    /**
     * Minimal cron support: the hour field of the 6-field expression is matched against the current
     * hour, and '*' means every hour.
     */
    private boolean dueNow(ReportSubscription subscription) {
        String cron = subscription.getCron();
        if (cron == null || cron.isBlank()) {
            return false;
        }
        String[] parts = cron.trim().split("\\s+");
        if (parts.length < 6) {
            return false;
        }
        String hour = parts[2];
        if ("*".equals(hour)) {
            return true;
        }
        try {
            return Integer.parseInt(hour) == LocalDateTime.now().getHour();
        } catch (NumberFormatException ex) {
            return false;
        }
    }
}