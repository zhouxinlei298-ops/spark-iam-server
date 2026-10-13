package org.apollo.integration.admin.dubbo;

import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import org.apollo.oauth.administration.api.protection.ProtectedFieldRevealAdministrationOperations;
import org.apollo.oauth.administration.api.protection.ProtectedFieldRevealCommand;
import org.apollo.oauth.administration.api.protection.ProtectedFieldRevealResult;
import org.springframework.stereotype.Component;

/**
 * 受信任受保护字段明文揭示 Administration API 的 Dubbo 传输适配器。
 *
 * @author zhouxinlei
 * @since 2026-08-20
 */
@Component
@RequiredArgsConstructor
public class DubboProtectedFieldRevealAdministrationOperations implements ProtectedFieldRevealAdministrationOperations {

    @DubboReference
    private ProtectedFieldRevealAdministrationOperations delegate;

    /**
     * 转发批量明文揭示命令。
     *
     * @param command 批量明文揭示命令
     * @return 批量明文揭示结果
     */
    @Override
    public ProtectedFieldRevealResult reveal(ProtectedFieldRevealCommand command) {
        return delegate.reveal(command);
    }
}
