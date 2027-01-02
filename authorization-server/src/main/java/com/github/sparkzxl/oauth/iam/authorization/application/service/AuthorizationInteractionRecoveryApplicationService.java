package com.github.sparkzxl.oauth.iam.authorization.application.service;

import com.github.sparkzxl.iam.core.oauth2.OAuth2ErrorCodes;
import com.github.sparkzxl.iam.core.oauth2.OAuth2ParameterNames;
import com.github.sparkzxl.iam.spring.web.server.interaction.recovery.AuthorizationInteractionRecoveryService;
import com.github.sparkzxl.iam.spring.web.server.interaction.recovery.InteractionRecoveryReissue;
import com.github.sparkzxl.iam.spring.web.server.interaction.recovery.InteractionRecoveryRecord;
import com.github.sparkzxl.iam.spring.web.server.interaction.recovery.InteractionRecoveryTokens;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.shared.domain.model.InteractionFrontendRegistry;
import com.github.sparkzxl.oauth.iam.authorization.application.model.InteractionRecoveryRedirectVO;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 交互失效只读恢复提示的应用服务。
 * </p>
 *
 * <p>ADR-0004 的两段式恢复第一段：只判定分类与可恢复性，不消费恢复记录、不改任何状态。</p>
 *
 * <ul>
 *   <li>出口 A：{@code 303} → 原 Client <b>已登记</b>的回调地址，附原 {@code state}、标准错误码
 *   {@code temporarily_unavailable} 与一次性 {@code recovery_token}；</li>
 *   <li>出口 B：{@code 303} → 宿主受控异常页 {@code <默认前端 origin><error-path>?error=invalid_interaction&tenant=…}
 *   （地址只来自部署登记配置 {@code spark.iam.interaction-frontends.frontends[].error-path}，未声明时 {@code /auth/error}）。</li>
 * </ul>
 *
 * <p>公开协议面只用标准错误码：{@code interaction_expired} 之类的扩展码不进公开错误码表。目标地址只取自
 * 恢复记录中的已校验回调，绝不接受前端传入的 {@code client_id} / 租户 / 回调。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-11
 */
@Service
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
@Slf4j
public class AuthorizationInteractionRecoveryApplicationService {

    /**
     * 出口 B 使用的宿主分类码（与框架 {@code invalid_interaction} 保持一致）。
     */
    public static final String ERROR_INVALID_INTERACTION = OAuth2ErrorCodes.INVALID_INTERACTION;

    /**
     * 出口 A 使用的标准授权错误码（RFC 6749 §4.1.2.1）。
     */
    public static final String ERROR_TEMPORARILY_UNAVAILABLE = OAuth2ErrorCodes.TEMPORARILY_UNAVAILABLE;

    private final AuthorizationInteractionRecoveryService recoveryService;
    private final InteractionFrontendRegistry frontendRegistry;

    /**
     * 创建交互失效恢复应用服务。
     *
     * @param recoveryService  框架交互失效恢复服务
     * @param frontendRegistry 部署级交互页前端登记表（受控异常页落点）
     */
    public AuthorizationInteractionRecoveryApplicationService(
            AuthorizationInteractionRecoveryService recoveryService,
            InteractionFrontendRegistry frontendRegistry) {
        this.recoveryService = recoveryService;
        this.frontendRegistry = frontendRegistry;
    }

    /**
     * 解析只读恢复提示的顶层导航目标。
     *
     * <p>任何失败都收敛为出口 B：恢复是增强而非协议要求，不能让用户看到框架堆栈或协议 JSON。
     * 日志只记交互标识摘要与出口，不记 {@code state}、恢复记录内容或 {@code recovery_token}。</p>
     *
     * @param interactionId 交互标识
     * @param csrfToken     页面持有的交互 CSRF 令牌
     * @return 顶层导航结果
     */
    public InteractionRecoveryRedirectVO recovery(String interactionId, String csrfToken) {
        Optional<InteractionRecoveryReissue> reissue;
        try {
            reissue = recoveryService.issueReissue(interactionId, csrfToken);
        } catch (RuntimeException exception) {
            log.error("interaction recovery reissue failed; falling back to controlled error page: "
                            + "interactionRef={}, errorType={}",
                    InteractionRecoveryTokens.reference(interactionId), exception.getClass().getSimpleName(),
                    exception);
            reissue = Optional.empty();
        }
        if (reissue.isPresent()) {
            log.info("interaction recovery reissued: interactionRef={}, outcome=REISSUED",
                    InteractionRecoveryTokens.reference(interactionId));
            return new InteractionRecoveryRedirectVO()
                    .setLocation(exitARedirect(reissue.get()))
                    .setRecovered(true);
        }
        log.info("interaction recovery exit B: interactionRef={}, outcome=EXIT_B",
                InteractionRecoveryTokens.reference(interactionId));
        return new InteractionRecoveryRedirectVO()
                .setLocation(controlledErrorPage(interactionId))
                .setRecovered(false);
    }

    /**
     * 构造出口 A：在原 Client 已登记回调上追加标准错误码、原 state 与一次性恢复令牌。
     *
     * @param reissue 出口 A 结果
     * @return 绝对回调地址
     */
    private static String exitARedirect(InteractionRecoveryReissue reissue) {
        Map<String, String> parameters = new LinkedHashMap<>();
        parameters.put(OAuth2ParameterNames.ERROR, ERROR_TEMPORARILY_UNAVAILABLE);
        if (StringUtils.isNotBlank(reissue.state())) {
            parameters.put(OAuth2ParameterNames.STATE, reissue.state());
        }
        parameters.put(AuthorizationInteractionRecoveryService.PARAMETER_RECOVERY_TOKEN,
                reissue.recoveryToken());
        return buildQueryParam(reissue.redirectUri().toString(), parameters);
    }

    /**
     * 在基础地址上追加查询参数。
     *
     * <p>与原框架工具实现保持完全一致的语义：参数为空时原样返回；基础地址已含 {@code ?} 时用
     * {@code &} 续接；键与值均做 UTF-8 URL 编码，空值按空串处理。</p>
     *
     * @param base       基础地址
     * @param parameters 查询参数
     * @return 追加参数后的地址
     */
    private static String buildQueryParam(String base, Map<String, String> parameters) {
        if (parameters == null || parameters.isEmpty()) {
            return base;
        }
        StringBuilder builder = new StringBuilder(base);
        builder.append(base.contains("?") ? "&" : "?");
        boolean first = true;
        for (Map.Entry<String, String> entry : parameters.entrySet()) {
            if (!first) {
                builder.append("&");
            }
            builder.append(urlEncode(entry.getKey())).append("=").append(urlEncode(entry.getValue()));
            first = false;
        }
        return builder.toString();
    }

    private static String urlEncode(String value) {
        try {
            return URLEncoder.encode(value == null ? "" : value, "UTF-8");
        } catch (UnsupportedEncodingException ex) {
            throw new IllegalStateException("UTF-8 is not available", ex);
        }
    }

    /**
     * 构造出口 B：受控异常页地址。
     *
     * <p>落地地址完全由部署配置决定：默认前端登记项声明的
     * {@code spark.iam.interaction-frontends.frontends[].error-path}（未声明时为 {@code /auth/error}）拼在该登记项
     * origin 之下。非法路径在启动期 fail-closed，因此这里不再保留硬编码兜底路径——兜底一旦写死，配置改了
     * 异常页也会把用户送到部署之外或不存在的地址。</p>
     *
     * <p>租户只用于页面展示：恢复记录不可读（例如存储故障）时按"租户未知"降级，异常页仍是配置声明的绝对地址，
     * 不把用户暴露给框架错误页或协议 JSON。</p>
     *
     * @param interactionId 交互标识
     * @return 受控异常页绝对地址
     */
    private String controlledErrorPage(String interactionId) {
        return frontendRegistry.errorUrl(ERROR_INVALID_INTERACTION, tenantOf(interactionId)).toString();
    }

    /**
     * 读取交互所属租户（仅用于异常页展示）。
     *
     * @param interactionId 交互标识
     * @return 租户标识；恢复记录不存在或不可读时为空
     */
    private String tenantOf(String interactionId) {
        try {
            return recoveryService.findRecord(interactionId)
                    .map(InteractionRecoveryRecord::tenantId)
                    .orElse(null);
        } catch (RuntimeException exception) {
            log.error("failed to read interaction recovery record; using controlled error page without tenant: "
                            + "interactionRef={}, errorType={}",
                    InteractionRecoveryTokens.reference(interactionId), exception.getClass().getSimpleName(),
                    exception);
            return null;
        }
    }
}
