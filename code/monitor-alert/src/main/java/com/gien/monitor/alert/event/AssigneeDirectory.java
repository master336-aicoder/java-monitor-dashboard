package com.gien.monitor.alert.event;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.gien.monitor.dao.entity.SysUser;
import com.gien.monitor.dao.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal operator directory for the assignee picker. Deliberately narrower than the user
 * administration API so that alert operators do not need the {@code system:user} permission.
 */
@Service
@RequiredArgsConstructor
public class AssigneeDirectory {

    private final SysUserMapper userMapper;

    public List<Map<String, Object>> list() {
        List<SysUser> users = userMapper.selectList(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getStatus, "ACTIVE")
                .orderByAsc(SysUser::getId));
        List<Map<String, Object>> result = new ArrayList<>();
        for (SysUser user : users) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", user.getId());
            item.put("username", user.getUsername());
            item.put("realName", user.getRealName());
            result.add(item);
        }
        return result;
    }
}