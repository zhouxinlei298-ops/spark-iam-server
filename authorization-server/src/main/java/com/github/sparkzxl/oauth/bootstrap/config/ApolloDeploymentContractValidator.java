package com.github.sparkzxl.oauth.bootstrap.config;

import java.util.ArrayList;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.shared.domain.model.DeploymentIssuerAddresses;
import com.github.sparkzxl.oauth.sharedkernel.deployment.DeploymentContract;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * <p>部署契约启动一致性校验。</p>
 *
 * <p>契约形状在值对象构造期校验；本组件补充框架 issuer 相等性和废弃键残留检查。
 * 任何部署地址契约错误都必须阻断启动，避免把不可信 origin、错误 issuer 或旧配置静默带入运行期。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-10
 */
@Slf4j
@Component
public class ApolloDeploymentContractValidator implements InitializingBean {

    private static final String[] DEPRECATED_KEYS = {
            "web-issuer", "server-issuer", "server-internal-base-uri",
            "apollo.authorization-server.issuer", "dynamic-issuer",
            "spark-iam.bff.frontend-base-uri", "spark-iam.bff.admin-api-base-uri",
            "spark-iam.bff.tenant-context-signing-secret"
    };

    private final DeploymentContract contract;
    private final DeploymentIssuerAddresses issuerAddresses;
    private final Environment environment;

    /**
     * 创建部署契约启动校验器。
     *
     * @param contract        部署契约
     * @param issuerAddresses issuer 只读视图
     * @param environment     配置环境
     */
    public ApolloDeploymentContractValidator(DeploymentContract contract,
                                             DeploymentIssuerAddresses issuerAddresses,
                                             Environment environment) {
        this.contract = contract;
        this.issuerAddresses = issuerAddresses;
        this.environment = environment;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void afterPropertiesSet() {
        List<String> errors = new ArrayList<>();
        if (!contract.issuer().toString().equals(issuerAddresses.getSparkIamIssuer())) {
            errors.add("spark-iam.authorization-server.issuer=" + issuerAddresses.getSparkIamIssuer());
        }
        for (String key : DEPRECATED_KEYS) {
            if (environment.getProperty(key) != null) {
                errors.add("deprecated-property=" + key);
            }
        }
        if (!errors.isEmpty()) {
            throw new IllegalStateException("deployment contract validation failed: " + errors);
        }
        log.info("deployment contract verified: browserOrigin={}, issuer={}, internalBaseUri={}",
                contract.browserOrigin(), contract.issuer(), contract.internalBaseUri());
    }
}
