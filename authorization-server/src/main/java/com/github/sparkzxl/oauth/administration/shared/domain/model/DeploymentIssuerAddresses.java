package com.github.sparkzxl.oauth.administration.shared.domain.model;

import lombok.Getter;
import com.github.sparkzxl.oauth.sharedkernel.deployment.DeploymentContract;

/**
 * <p>只读部署 issuer 视图。</p>
 *
 * <p>部署 issuer 从契约派生；SparkIAM 框架协议键仍由其所有者配置并提供，启动校验保证它与契约严格相等。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18
 */
@Getter
public class DeploymentIssuerAddresses {

    private final String deploymentIssuer;
    private final String sparkIamIssuer;

    /**
     * 创建只读部署 issuer 视图。
     *
     * @param contract       部署契约
     * @param sparkIamIssuer SparkIAM 授权服务器 issuer
     */
    public DeploymentIssuerAddresses(DeploymentContract contract,
                                     String sparkIamIssuer) {
        this.deploymentIssuer = contract.issuer().toString();
        this.sparkIamIssuer = sparkIamIssuer;
    }
}
