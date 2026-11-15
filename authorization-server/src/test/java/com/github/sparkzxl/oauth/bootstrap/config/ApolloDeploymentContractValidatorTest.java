package com.github.sparkzxl.oauth.bootstrap.config;

import com.github.sparkzxl.oauth.administration.shared.domain.model.DeploymentContractTestSupport;
import com.github.sparkzxl.oauth.administration.shared.domain.model.DeploymentIssuerAddresses;
import com.github.sparkzxl.oauth.sharedkernel.deployment.DeploymentContract;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 部署契约启动一致性校验测试。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-10
 */
class ApolloDeploymentContractValidatorTest {

    private static final String BROWSER_ORIGIN = "http://localhost:3000";
    private static final String ISSUER = BROWSER_ORIGIN + "/api";

    @Test
    void consistentContractPasses() {
        ApolloDeploymentContractValidator validator = new ApolloDeploymentContractValidator(
                DeploymentContractTestSupport.contract(BROWSER_ORIGIN),
                issuerAddresses(DeploymentContractTestSupport.contract(BROWSER_ORIGIN), ISSUER),
                new MockEnvironment());

        assertDoesNotThrow(validator::afterPropertiesSet);
    }

    @Test
    void sparkIssuerMismatchBlocksStartupWithoutASoftFailSwitch() {
        DeploymentContract deploymentContract = DeploymentContractTestSupport.contract(BROWSER_ORIGIN);
        ApolloDeploymentContractValidator validator = new ApolloDeploymentContractValidator(
                deploymentContract, issuerAddresses(deploymentContract, "https://iam.example.net"),
                new MockEnvironment());

        IllegalStateException exception = assertThrows(IllegalStateException.class, validator::afterPropertiesSet);

        assertTrue(exception.getMessage().contains("spark-iam.authorization-server.issuer"));
    }

    @Test
    void deprecatedDeploymentPropertyBlocksStartup() {
        DeploymentContract deploymentContract = DeploymentContractTestSupport.contract(BROWSER_ORIGIN);
        MockEnvironment environment = new MockEnvironment();
        environment.setProperty("web-issuer", BROWSER_ORIGIN);
        ApolloDeploymentContractValidator validator = new ApolloDeploymentContractValidator(
                deploymentContract, issuerAddresses(deploymentContract, ISSUER), environment);

        IllegalStateException exception = assertThrows(IllegalStateException.class, validator::afterPropertiesSet);

        assertTrue(exception.getMessage().contains("deprecated-property=web-issuer"));
    }

    private static DeploymentIssuerAddresses issuerAddresses(DeploymentContract deploymentContract,
                                                             String sparkIamIssuer) {
        return new DeploymentIssuerAddresses(deploymentContract, sparkIamIssuer);
    }
}
