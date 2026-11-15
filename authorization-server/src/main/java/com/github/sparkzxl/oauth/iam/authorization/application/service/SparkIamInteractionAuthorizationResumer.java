package com.github.sparkzxl.oauth.iam.authorization.application.service;

import com.github.sparkzxl.iam.core.response.IamResponse;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionContext;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionOrchestrator;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * SparkIam交互授权Resumer。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Service
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class SparkIamInteractionAuthorizationResumer implements InteractionAuthorizationResumer {

    private final AuthorizationInteractionOrchestrator authorizationInteractionOrchestrator;

    /**
     * SparkIamInteractionAuthorizationResumer构造器。
     *
     * @param authorizationInteractionOrchestrator 授权交互Orchestrator参数
     */
    public SparkIamInteractionAuthorizationResumer(
            AuthorizationInteractionOrchestrator authorizationInteractionOrchestrator) {
        this.authorizationInteractionOrchestrator = authorizationInteractionOrchestrator;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public IamResponse resume(AuthorizationInteractionContext context, String csrfToken,
                              AuthenticatedIdentity identity) {
        return authorizationInteractionOrchestrator.resume(context.interactionId(), csrfToken, context.subject(),
                identity, false);
    }
}
