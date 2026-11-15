package com.github.sparkzxl.oauth.administration.platform.application.event;

import cn.hutool.core.util.StrUtil;
import com.github.sparkzxl.core.constant.enums.MultiTenantType;
import com.github.sparkzxl.mybatis.properties.DataProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.platform.application.service.LoginLogService;
import com.github.sparkzxl.oauth.iam.authorization.application.event.LoginEvent;
import com.github.sparkzxl.oauth.sharedkernel.identity.LoginStatus;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * 登录监听事件
 *
 * @author zhouxinlei
 * @since 2025-04-24 09:16:30
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class LoginListener {

    private final LoginLogService loginLogService;
    private final DataProperties dataProperties;

    /**
     * 保存Sys日志。
     *
     * @param event 事件参数
     */
    @Async
    @EventListener({LoginEvent.class})
    public void saveSysLog(LoginEvent event) {
        LoginStatus loginStatus = (LoginStatus) event.getSource();
        if (!MultiTenantType.NONE.eq(dataProperties.getMultiTenantType()) && StrUtil.isEmpty(loginStatus.getTenantId())) {
            log.warn("忽略记录登录日志:{}", loginStatus);
            return;
        }
        loginLogService.save(loginStatus.getTenantId(), loginStatus.getId(),
                loginStatus.getAccount(), loginStatus.getUa(), loginStatus.getIp(), loginStatus.getLocation(),
                loginStatus.getDescription());
    }
}
