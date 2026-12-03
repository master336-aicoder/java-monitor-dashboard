package com.gien.monitor.domain.collect;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gien.monitor.common.api.PageResult;
import com.gien.monitor.common.exception.BizException;
import com.gien.monitor.common.exception.ErrorCode;
import com.gien.monitor.dao.entity.CollectRun;
import com.gien.monitor.dao.entity.CollectRunLog;
import com.gien.monitor.dao.entity.CollectTask;
import com.gien.monitor.dao.mapper.CollectRunLogMapper;
import com.gien.monitor.dao.mapper.CollectRunMapper;
import com.gien.monitor.dao.mapper.CollectTaskMapper;
import com.gien.monitor.domain.support.PageQuery;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CollectTaskService {

    private final CollectTaskMapper collectTaskMapper;
    private final CollectRunMapper collectRunMapper;
    private final CollectRunLogMapper collectRunLogMapper;

    public PageResult<CollectTask> page(PageQuery query, String pluginCode, Integer enabled) {
        LambdaQueryWrapper<CollectTask> wrapper = new LambdaQueryWrapper<CollectTask>()
                .eq(StringUtils.hasText(pluginCode), CollectTask::getPluginCode, pluginCode)
                .eq(enabled != null, CollectTask::getEnabled, enabled)
                .like(StringUtils.hasText(query.getKeyword()), CollectTask::getName, query.getKeyword())
                .orderByDesc(CollectTask::getId);
        Page<CollectTask> page = collectTaskMapper.selectPage(new Page<>(query.safePage(), query.safeSize()), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize());
    }

    public List<CollectTask> listEnabled() {
        return collectTaskMapper.selectList(new LambdaQueryWrapper<CollectTask>().eq(CollectTask::getEnabled, 1));
    }

    public CollectTask get(Long id) {
        CollectTask task = collectTaskMapper.selectById(id);
        if (task == null) {
            throw BizException.of(ErrorCode.A3001);
        }
        return task;
    }

    @Transactional
    public CollectTask create(CollectTask task) {
        task.setId(null);
        task.setCreatedAt(LocalDateTime.now());
        task.setUpdatedAt(LocalDateTime.now());
        if (task.getEnabled() == null) {
            task.setEnabled(1);
        }
        if (task.getTimeoutMs() == null) {
            task.setTimeoutMs(10000);
        }
        collectTaskMapper.insert(task);
        return task;
    }

    @Transactional
    public CollectTask update(Long id, CollectTask patch) {
        get(id);
        patch.setId(id);
        patch.setCreatedAt(null);
        patch.setUpdatedAt(LocalDateTime.now());
        collectTaskMapper.updateById(patch);
        return get(id);
    }

    @Transactional
    public void delete(Long id) {
        get(id);
        collectTaskMapper.deleteById(id);
    }

    public CollectRun startRun(Long taskId, String runId) {
        CollectRun run = new CollectRun();
        run.setTaskId(taskId);
        run.setRunId(runId);
        run.setStatus("RUNNING");
        run.setStartedAt(LocalDateTime.now());
        run.setTotalCount(0);
        run.setSuccessCount(0);
        run.setFailCount(0);
        collectRunMapper.insert(run);
        return run;
    }

    public void finishRun(CollectRun run, String status, int total, int success, int fail, String message) {
        run.setStatus(status);
        run.setTotalCount(total);
        run.setSuccessCount(success);
        run.setFailCount(fail);
        run.setMessage(message);
        run.setFinishedAt(LocalDateTime.now());
        collectRunMapper.updateById(run);
        CollectTask task = collectTaskMapper.selectById(run.getTaskId());
        if (task != null) {
            task.setLastRunAt(LocalDateTime.now());
            collectTaskMapper.updateById(task);
        }
    }

    public void log(String runId, String target, String status, int costMs, String errorCode, String message) {
        CollectRunLog log = new CollectRunLog();
        log.setRunId(runId);
        log.setTarget(target);
        log.setStatus(status);
        log.setCostMs(costMs);
        log.setErrorCode(errorCode);
        log.setMessage(message);
        log.setCreatedAt(LocalDateTime.now());
        collectRunLogMapper.insert(log);
    }

    public PageResult<CollectRun> runs(Long taskId, PageQuery query) {
        LambdaQueryWrapper<CollectRun> wrapper = new LambdaQueryWrapper<CollectRun>()
                .eq(taskId != null, CollectRun::getTaskId, taskId)
                .orderByDesc(CollectRun::getId);
        Page<CollectRun> page = collectRunMapper.selectPage(new Page<>(query.safePage(), query.safeSize()), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize());
    }

    public List<CollectRunLog> runLogs(String runId) {
        return collectRunLogMapper.selectList(new LambdaQueryWrapper<CollectRunLog>()
                .eq(CollectRunLog::getRunId, runId).orderByAsc(CollectRunLog::getId).last("limit 500"));
    }
}
