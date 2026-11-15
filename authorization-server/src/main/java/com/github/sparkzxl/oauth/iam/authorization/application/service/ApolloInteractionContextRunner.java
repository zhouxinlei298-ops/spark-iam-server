package com.github.sparkzxl.oauth.iam.authorization.application.service;

import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.OauthContextManager;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionContext;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionStore;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.iam.authorization.application.exception.AuthorizationInteractionException;
import com.github.sparkzxl.oauth.iam.authorization.application.exception.InteractionActionIoException;
import com.github.sparkzxl.oauth.iam.shared.context.InteractionOauthContextResolver;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Objects;

/**
 * <p>
 * 交互接口层的唯一 {@code OauthContext} 绑定助手。
 * </p>
 *
 * <p>交互入口共 5 个（{@code getInteraction} / {@code resume} / {@code deny} /
 * {@code socialAuthorize} / {@code socialCallback}），每个入口都必须"绑定一次 + 缺上下文 fail-closed"。
 * 本类把这四步收敛到一处：解析 interactionId → 读取冻结的交互快照 → 解析 {@link OauthContext} →
 * 在上下文作用域内执行动作；交互不存在按 {@code not_found}、上下文不完整按
 * {@code invalid_interaction} 失败，绝不无上下文执行。</p>
 *
 * <p>职责边界：不做 body 缓存、不做 interactionId 提取（调用方已从路径变量 / DTO / {@code state} 参数取得），
 * 不做 CSRF 校验（由应用服务负责），只负责绑定与失败语义统一。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 10:00:00
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloInteractionContextRunner {

    private final AuthorizationInteractionStore interactionStore;
    private final InteractionOauthContextResolver interactionResolver;
    private final OauthContextManager oauthContextManager;

    /**
     * 创建交互上下文绑定助手。
     *
     * @param interactionStore    授权交互状态存储
     * @param interactionResolver 交互快照上下文解析器
     * @param oauthContextManager 上下文绑定管理器
     */
    public ApolloInteractionContextRunner(AuthorizationInteractionStore interactionStore,
                                          InteractionOauthContextResolver interactionResolver,
                                          OauthContextManager oauthContextManager) {
        this.interactionStore = Objects.requireNonNull(interactionStore, "interactionStore must not be null");
        this.interactionResolver = Objects.requireNonNull(interactionResolver, "interactionResolver must not be null");
        this.oauthContextManager = Objects.requireNonNull(oauthContextManager, "oauthContextManager must not be null");
    }

    /**
     * 在交互快照上下文作用域内执行动作。
     *
     * @param interactionId 授权交互标识
     * @param action        作用域内执行的动作
     * @param <T>           动作结果类型
     * @return 动作结果
     * @throws IOException                       动作抛出的 IO 异常
     * @throws AuthorizationInteractionException 交互缺失或无法建立上下文时抛出
     */
    public <T> T run(String interactionId, InteractionAction<T> action) throws IOException {
        Objects.requireNonNull(action, "action must not be null");
        return runWithContext(interactionId, interaction -> action.execute());
    }

    /**
     * 在交互快照上下文作用域内执行动作，并把已解析的交互快照交给动作。
     *
     * <p>入口层与应用服务因此共用同一次快照读取：应用服务不再重复
     * {@code interactionStore.findById}。交互缺失或无法解析 OauthContext 时按
     * {@code not_found} 失败；上下文不完整按 {@code invalid_interaction} 失败。两种缺失都不执行动作。</p>
     *
     * @param interactionId 授权交互标识
     * @param action        接收已解析交互快照的动作
     * @param <T>           动作结果类型
     * @return 动作结果
     * @throws IOException                       动作抛出的 IO 异常
     * @throws AuthorizationInteractionException 交互缺失或无法建立上下文时抛出
     */
    public <T> T runWithContext(String interactionId, ContextualInteractionAction<T> action) throws IOException {
        Objects.requireNonNull(action, "action must not be null");
        AuthorizationInteractionContext interaction = requireInteraction(interactionId);
        OauthContext context = interactionResolver.resolve(interaction)
                .orElseThrow(() -> AuthorizationInteractionException.invalidInteraction());
        try {
            return oauthContextManager.execute(context, () -> {
                try {
                    return action.execute(interaction);
                } catch (IOException exception) {
                    throw new InteractionActionIoException(exception);
                }
            });
        } catch (InteractionActionIoException failure) {
            throw failure.getIOException();
        }
    }

    private AuthorizationInteractionContext requireInteraction(String interactionId) {
        if (StringUtils.isBlank(interactionId)) {
            throw AuthorizationInteractionException.invalidRequestParameter();
        }
        return interactionStore.findById(interactionId)
                .orElseThrow(AuthorizationInteractionException::interactionNotFound);
    }

    /**
     * 允许抛出受检 {@link IOException} 的交互动作。
     *
     * @param <T> 动作结果类型
     * @author zhouxinlei
     * @since 2026-09-12
     */
    @FunctionalInterface
    public interface InteractionAction<T> {

        /**
         * 执行动作。
         *
         * @return 动作结果
         * @throws IOException IO 异常
         */
        T execute() throws IOException;
    }

    /**
     * 接收已解析交互快照、允许抛出受检 {@link IOException} 的交互动作。
     *
     * @param <T> 动作结果类型
     * @author zhouxinlei
     * @since 2026-09-12
     */
    @FunctionalInterface
    public interface ContextualInteractionAction<T> {

        /**
         * 执行动作。
         *
         * @param interaction 入口层已解析的交互快照
         * @return 动作结果
         * @throws IOException IO 异常
         */
        T execute(AuthorizationInteractionContext interaction) throws IOException;
    }

}
