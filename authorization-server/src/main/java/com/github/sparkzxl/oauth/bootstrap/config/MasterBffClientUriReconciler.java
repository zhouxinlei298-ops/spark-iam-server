package com.github.sparkzxl.oauth.bootstrap.config;

import java.time.LocalDateTime;
import java.util.Objects;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClient;
import com.github.sparkzxl.oauth.administration.shared.domain.model.InteractionFrontendRegistry;
import com.github.sparkzxl.oauth.sharedkernel.oauth.OauthConstant;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * <p>
 * master BFF 客户端回调地址启动对账器。
 * </p>
 *
 * <p>{@code spark-user-web} 固定承载 {@code user-web-bff}，浏览器回调恒为
 * {@code /api/bff/callback} 与 {@code /api/bff/logout-callback}。本组件在启动完成后把该登记项
 * 的 origin 写回 master OAuth 客户端，避免环境专用 SQL 与部署契约产生双份事实来源。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-11
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "spark-iam.bff", name = "enabled", havingValue = "true")
public class MasterBffClientUriReconciler implements ApplicationRunner {

    private static final String BFF_FRONTEND_APP_ID = "spark-user-web";
    private static final String BFF_CALLBACK_PATH = "/api/bff/callback";
    private static final String BFF_LOGOUT_CALLBACK_PATH = "/api/bff/logout-callback";
    private static final long BOOTSTRAP_UPDATED_BY = 0L;

    private final InteractionFrontendRegistry frontendRegistry;
    private final ApplicationClientRepository applicationClientRepository;

    /**
     * 创建 master BFF 客户端回调地址启动对账器。
     *
     * @param frontendRegistry            交互前端登记表
     * @param applicationClientRepository 客户端配置仓储
     */
    public MasterBffClientUriReconciler(InteractionFrontendRegistry frontendRegistry,
                                        ApplicationClientRepository applicationClientRepository) {
        this.frontendRegistry = frontendRegistry;
        this.applicationClientRepository = applicationClientRepository;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void run(ApplicationArguments args) {
        if (!BFF_FRONTEND_APP_ID.equals(frontendRegistry.defaultAppId())) {
            throw new IllegalStateException("BFF frontend must be the default interaction frontend: "
                    + BFF_FRONTEND_APP_ID);
        }
        InteractionFrontendRegistry.Frontend frontend = frontendRegistry.find(BFF_FRONTEND_APP_ID)
                .orElseThrow(() -> new IllegalStateException(
                        "BFF interaction frontend is not registered: " + BFF_FRONTEND_APP_ID));
        if (!frontend.isActive()) {
            throw new IllegalStateException("BFF interaction frontend must be ACTIVE: " + BFF_FRONTEND_APP_ID);
        }
        if (frontend.getOrigin() == null || StringUtils.isBlank(frontend.getOrigin().toString())) {
            throw new IllegalStateException("BFF interaction frontend origin is required: " + BFF_FRONTEND_APP_ID);
        }
        String redirectUri = frontend.getOrigin().resolve(BFF_CALLBACK_PATH).toASCIIString();
        String logoutRedirectUri = frontend.getOrigin().resolve(BFF_LOGOUT_CALLBACK_PATH).toASCIIString();
        ApplicationClient client = applicationClientRepository.getByAppId(OauthConstant.APP_ID_MASTER);
        if (client == null) {
            throw new IllegalStateException("master BFF client is missing");
        }
        if (Objects.equals(client.getRedirectUri(), redirectUri)
                && Objects.equals(client.getLogoutRedirectUri(), logoutRedirectUri)) {
            log.info("master BFF client redirect URIs already reconciled: redirectUri={}, logoutRedirectUri={}",
                    redirectUri, logoutRedirectUri);
            return;
        }
        int affected = applicationClientRepository.updateRedirectUrisByAppId(OauthConstant.APP_ID_MASTER, redirectUri,
                logoutRedirectUri, LocalDateTime.now(), BOOTSTRAP_UPDATED_BY);
        if (affected != 1) {
            throw new IllegalStateException("master BFF client redirect URI reconciliation failed: affected="
                    + affected);
        }
        log.info("master BFF client redirect URIs reconciled: redirectUri={}, logoutRedirectUri={}",
                redirectUri, logoutRedirectUri);
    }
}
