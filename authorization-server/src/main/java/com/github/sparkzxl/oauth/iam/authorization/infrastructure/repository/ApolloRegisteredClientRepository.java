package com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository;

import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.client.RegisteredClientNotFoundException;
import com.github.sparkzxl.iam.server.client.RegisteredClientRejectedException;
import com.github.sparkzxl.iam.server.client.RegisteredClientRepository;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.shared.contract.application.RegisteredClientSnapshot;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.ApolloProtocolPolicyService;
import com.github.sparkzxl.oauth.sharedkernel.application.ApplicationId;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Thin SparkIAM entry point for Apollo-owned registered clients.
 *
 * <p>本实现不做任何缓存：禁用凭据、租户归属与策略行都是安全敏感数据，每次调用都消费新鲜的不可变快照。
 * "同一次 HTTP 请求内只解析一次"由框架在装配阶段统一提供——SpringIAM 会把本 Bean 包装为
 * {@code ExecutionScopedRegisteredClientRepository}，在一次执行域内复用已解析结果，域外与异步派发
 * 场景自动回退为逐次解析。因此宿主无需（也无法漏掉）任何缓存接入代码，禁用与轮换仍在下一请求立即生效。
 * 该解析复用域与安全上下文绑定域（{@code OauthContextHolder}）的区别见
 * {@code spark-iam/docs/18-oauth-context-binding.md} 18.4.1。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Component
@Slf4j
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloRegisteredClientRepository implements RegisteredClientRepository {

    private final RegisteredClientSnapshotQueryPort snapshotQuery;
    private final RegisteredClientSnapshotAssembler snapshotAssembler;
    private final ApolloProtocolPolicyService protocolPolicyService;

    /**
     * ApolloRegisteredClientRepository构造器。
     *
     * @param snapshotQuery         快照查询条件
     * @param snapshotAssembler     快照Assembler参数
     * @param protocolPolicyService 协议策略服务参数
     */
    public ApolloRegisteredClientRepository(RegisteredClientSnapshotQueryPort snapshotQuery,
                                            RegisteredClientSnapshotAssembler snapshotAssembler,
                                            ApolloProtocolPolicyService protocolPolicyService) {
        this.snapshotQuery = snapshotQuery;
        this.snapshotAssembler = snapshotAssembler;
        this.protocolPolicyService = protocolPolicyService;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RegisteredClient findByClientId(String clientId) {
        if (StringUtils.isBlank(clientId)) {
            throw new RegisteredClientNotFoundException();
        }
        Optional<RegisteredClientSnapshot> snapshot = snapshotQuery.findByApplicationId(ApplicationId.of(clientId));
        if (!snapshot.isPresent()) {
            throw new RegisteredClientNotFoundException();
        }
        RegisteredClientSnapshot registeredClientSnapshot = snapshot.get();
        if (!registeredClientSnapshot.isApplicationEnabled() || !registeredClientSnapshot.isClientEnabled()) {
            return rejected(clientId, "application is missing or disabled");
        }
        RegisteredClientSnapshotAssembler.AssemblyResult result = snapshotAssembler.assemble(
                registeredClientSnapshot, protocolPolicyService.enforcesMinimumAcr(clientId));
        if (!result.client().isPresent()) {
            return rejected(clientId, result.rejectionReason().orElse("client specification rejected the snapshot"));
        }
        RegisteredClient client = result.client().get();
        if (protocolPolicyService.evaluateClient(client).isDenied()) {
            return rejected(clientId, "protocol admission policy denied the client");
        }
        return client;
    }

    private RegisteredClient rejected(String clientId, String reason) {
        log.warn("SparkIAM rejected registered client [{}]: {}", clientId, reason);
        throw new RegisteredClientRejectedException(reason);
    }
}
