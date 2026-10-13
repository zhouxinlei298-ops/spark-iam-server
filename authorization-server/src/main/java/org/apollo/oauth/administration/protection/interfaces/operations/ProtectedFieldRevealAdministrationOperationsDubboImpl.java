package org.apollo.oauth.administration.protection.interfaces.operations;

import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import org.apollo.oauth.administration.api.protection.ProtectedFieldRevealAdministrationOperations;
import org.apollo.oauth.administration.api.protection.ProtectedFieldRevealCommand;
import org.apollo.oauth.administration.api.protection.ProtectedFieldRevealResult;
import org.apollo.oauth.administration.protection.application.service.ProtectedFieldRevealApplicationService;
import org.springframework.stereotype.Service;

/**
 * 受保护字段明文揭示 Dubbo 入口，调用方上下文由应用服务统一校验。
 *
 * @author zhouxinlei
 * @since 2026-08-20
 */
@Service
@DubboService
@RequiredArgsConstructor
public class ProtectedFieldRevealAdministrationOperationsDubboImpl implements ProtectedFieldRevealAdministrationOperations {
    private final ProtectedFieldRevealApplicationService applicationService;

    /**
     * 调用领域服务执行批量明文揭示。
     *
     * @param command 批量明文揭示命令
     * @return 批量明文揭示结果
     */
    @Override
    public ProtectedFieldRevealResult reveal(ProtectedFieldRevealCommand command) {
        return applicationService.reveal(command);
    }
}
