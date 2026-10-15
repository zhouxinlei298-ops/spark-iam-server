package org.apollo.oauth.administration.protection.interfaces.operations;

import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import org.apollo.oauth.administration.api.protection.ProtectedFieldRevealAdministrationOperations;
import org.apollo.oauth.administration.api.protection.ProtectedFieldRevealCommand;
import org.apollo.oauth.administration.api.protection.ProtectedFieldRevealResult;
import org.apollo.oauth.administration.api.shared.ForbiddenException;
import org.apollo.oauth.administration.protection.application.port.RevealCallerProvider;
import org.apollo.oauth.administration.protection.application.port.RevealCallerRegistry;
import org.apollo.oauth.administration.protection.application.service.ProtectedFieldRevealApplicationService;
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

    /**
     * 调用领域服务执行批量明文揭示。
     *
     * @param command 批量明文揭示命令
     * @return 批量明文揭示结果
     */
    @Override
    public ProtectedFieldRevealResult reveal(ProtectedFieldRevealCommand command) {
        String callerId = revealCallerProvider.currentCallerId();
        if (!revealCallerRegistry.isRegistered(callerId)) {
            throw new ForbiddenException("揭示调用方未登记: " + callerId);
        }
        return applicationService.reveal(command);
    }
}
