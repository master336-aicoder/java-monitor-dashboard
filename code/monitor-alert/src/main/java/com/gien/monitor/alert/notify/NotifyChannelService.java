package com.gien.monitor.alert.notify;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.gien.monitor.common.exception.BizException;
import com.gien.monitor.common.exception.ErrorCode;
import com.gien.monitor.dao.entity.NotifyChannel;
import com.gien.monitor.dao.entity.NotifyPolicy;
import com.gien.monitor.dao.mapper.NotifyChannelMapper;
import com.gien.monitor.dao.mapper.NotifyPolicyMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class NotifyChannelService {

    private final NotifyChannelMapper channelMapper;
    private final NotifyPolicyMapper policyMapper;

    public List<NotifyChannel> listChannels() {
        return channelMapper.selectList(new LambdaQueryWrapper<NotifyChannel>().orderByAsc(NotifyChannel::getId));
    }

    public List<NotifyChannel> listEnabledChannels() {
        return channelMapper.selectList(new LambdaQueryWrapper<NotifyChannel>().eq(NotifyChannel::getEnabled, 1));
    }

    public NotifyChannel getChannel(Long id) {
        NotifyChannel channel = channelMapper.selectById(id);
        if (channel == null) {
            throw BizException.of(ErrorCode.A4004);
        }
        return channel;
    }

    @Transactional
    public NotifyChannel saveChannel(NotifyChannel channel) {
        if (channel.getId() == null) {
            channel.setCreatedAt(LocalDateTime.now());
            if (channel.getEnabled() == null) {
                channel.setEnabled(1);
            }
            channelMapper.insert(channel);
        } else {
            channelMapper.updateById(channel);
        }
        return channel;
    }

    @Transactional
    public void deleteChannel(Long id) {
        channelMapper.deleteById(id);
    }

    public List<NotifyPolicy> listPolicies() {
        return policyMapper.selectList(new LambdaQueryWrapper<NotifyPolicy>().orderByAsc(NotifyPolicy::getId));
    }

    @Transactional
    public NotifyPolicy savePolicy(NotifyPolicy policy) {
        if (policy.getId() == null) {
            policyMapper.insert(policy);
        } else {
            policyMapper.updateById(policy);
        }
        return policy;
    }

    @Transactional
    public void deletePolicy(Long id) {
        policyMapper.deleteById(id);
    }
}