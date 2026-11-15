package com.github.sparkzxl.oauth.administration.platform.interfaces.operations;

import com.github.sparkzxl.oauth.administration.platform.interfaces.support.ProtectedFieldRevealContractMapper;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import com.github.sparkzxl.integration.admin.api.platform.protection.UserPlaintextDataAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.platform.protection.command.UserPlaintextDataCommand;
import com.github.sparkzxl.integration.admin.api.platform.protection.result.UserPlaintextDataResult;
import com.github.sparkzxl.integration.admin.api.shared.error.ForbiddenException;
import com.github.sparkzxl.oauth.administration.platform.application.port.RevealCallerProvider;
import com.github.sparkzxl.oauth.administration.platform.application.port.RevealCallerRegistry;
import com.github.sparkzxl.oauth.administration.platform.application.service.UserPlaintextDataApplicationService;
import org.springframework.stereotype.Service;

/**
 * 定向单用户明文数据揭示 Dubbo 入口。
 *
 * <p>provider 侧准入与批量揭示一致：进入组合服务前先用服务端派生的调用方标识做登记校验，
 * 未登记直接拒绝，使拒绝以契约的 {@code ADMN_403} 语义返回；揭示内核再做一次 fail-closed 校验，
 * 覆盖进程内调用路径。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-27
 */
@Service
@DubboService
@RequiredArgsConstructor
public class UserPlaintextDataAdministrationOperationsDubboImpl implements UserPlaintextDataAdministrationOperations {

    private final UserPlaintextDataApplicationService applicationService;
    private final RevealCallerProvider revealCallerProvider;
    private final RevealCallerRegistry revealCallerRegistry;
    private final com.github.sparkzxl.oauth.administration.platform.application.port.AdministrationDubboConsumerGuardPort consumerGuard;

    /**
     * 调用组合服务执行定向单用户明文数据揭示。
     *
     * @param command 定向揭示命令
     * @return 用户轮廓与按字段揭示结果
     */
    @Override
    public UserPlaintextDataResult revealUserData(UserPlaintextDataCommand command) {
        consumerGuard.assertAllowed();
        String callerId = revealCallerProvider.currentCallerId();
        if (!revealCallerRegistry.isRegistered(callerId)) {
            throw new ForbiddenException("揭示调用方未登记: " + callerId);
        }
        return ProtectedFieldRevealContractMapper.toContract(
                applicationService.revealUserData(ProtectedFieldRevealContractMapper.toApplication(command)));
    }
}
