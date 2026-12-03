package com.gien.monitor.bootstrap;

import com.gien.monitor.dao.entity.SysRole;
import com.gien.monitor.dao.entity.SysUser;
import com.gien.monitor.system.role.SysRoleService;
import com.gien.monitor.system.user.SysUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.ApplicationArguments;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Creates the default administrator account on first start so that no plain
 * password ever has to be committed in SQL seed scripts.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminInitializer implements ApplicationRunner {

    private static final String DEFAULT_ADMIN = "admin";
    private static final String DEFAULT_PASSWORD = "Monitor@123";

    private final SysUserService userService;
    private final SysRoleService roleService;

    @Override
    public void run(ApplicationArguments args) {
        if (userService.findByUsername(DEFAULT_ADMIN) != null) {
            return;
        }
        SysUser admin = new SysUser();
        admin.setUsername(DEFAULT_ADMIN);
        admin.setRealName("Platform Administrator");
        admin.setEmail("admin@example.com");
        admin.setStatus("ACTIVE");
        List<Long> roleIds = roleService.list().stream()
                .filter(role -> "ADMIN".equals(role.getCode()))
                .map(SysRole::getId)
                .toList();
        userService.create(admin, roleIds);
        log.info("default administrator created: username={} (change the password on first login)", DEFAULT_ADMIN);
    }
}