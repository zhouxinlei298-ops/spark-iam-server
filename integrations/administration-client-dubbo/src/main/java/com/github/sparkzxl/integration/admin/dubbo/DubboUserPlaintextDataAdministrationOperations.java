package com.github.sparkzxl.integration.admin.dubbo;

import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import com.github.sparkzxl.integration.admin.api.platform.protection.UserPlaintextDataAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.platform.protection.command.UserPlaintextDataCommand;
import com.github.sparkzxl.integration.admin.api.platform.protection.result.UserPlaintextDataResult;
import org.springframework.stereotype.Component;

/**
 * 定向单用户明文数据揭示 Administration API 的 Dubbo 传输适配器。
 *
 * @author zhouxinlei
 * @since 2026-10-27
 */
@Component
@RequiredArgsConstructor
public class DubboUserPlaintextDataAdministrationOperations implements UserPlaintextDataAdministrationOperations {

    @DubboReference
    private UserPlaintextDataAdministrationOperations delegate;

    /**
     * 转发定向单用户明文数据揭示命令。
     *
     * @param command 定向揭示命令
     * @return 用户轮廓与按字段揭示结果
     */
    @Override
    public UserPlaintextDataResult revealUserData(UserPlaintextDataCommand command) {
        return delegate.revealUserData(command);
    }
}
