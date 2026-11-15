package com.github.sparkzxl.oauth.administration.platform.interfaces.operations;

import com.github.sparkzxl.oauth.administration.platform.interfaces.support.ProtectedFieldRevealContractMapper;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import com.github.sparkzxl.integration.admin.api.platform.protection.ProtectedFieldRevealAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.platform.protection.command.ProtectedFieldRevealCommand;
import com.github.sparkzxl.integration.admin.api.platform.protection.result.ProtectedFieldRevealResult;
import com.github.sparkzxl.integration.admin.api.shared.error.ForbiddenException;
import com.github.sparkzxl.oauth.administration.platform.application.port.RevealCallerProvider;
import com.github.sparkzxl.oauth.administration.platform.application.port.RevealCallerRegistry;
import com.github.sparkzxl.oauth.administration.platform.application.service.ProtectedFieldRevealApplicationService;
import org.springframework.stereotype.Service;

/**
 * 受保护字段明文揭示 Dubbo 入口。
 *
 * <p>provider 侧准入：进入应用服务前先用服务端派生的调用方标识做登记校验，未登记直接拒绝，
 * 使拒绝以契约的 {@code ADMN_403} 语义返回，而不是折叠成传输错误；应用服务再做一次 fail-closed 校验，
 * 覆盖进程内调用路径。</p>
 *
 * @author zhouxinlei
 * @since 2026-08-20
 */
@Service
@DubboService
@RequiredArgsConstructor
public class ProtectedFieldRevealAdministrationOperationsDubboImpl implements ProtectedFieldRevealAdministrationOperations {
    private final ProtectedFieldRevealApplicationService applicationService;
    private final RevealCallerProvider revealCallerProvider;
    private final RevealCallerRegistry revealCallerRegistry;
    private final com.github.sparkzxl.oauth.administration.platform.application.port.AdministrationDubboConsumerGuardPort consumerGuard;

    /**
     * 调用领域服务执行批量明文揭示。
     *
     * @param command 批量明文揭示命令
     * @return 批量明文揭示结果
     */
    @Override
    public ProtectedFieldRevealResult reveal(ProtectedFieldRevealCommand command) {
        consumerGuard.assertAllowed();
        String callerId = revealCallerProvider.currentCallerId();
        if (!revealCallerRegistry.isRegistered(callerId)) {
            throw new ForbiddenException("揭示调用方未登记: " + callerId);
        }
        return ProtectedFieldRevealContractMapper.toContract(applicationService.reveal(ProtectedFieldRevealContractMapper.toApplication(command)));
    }
}
