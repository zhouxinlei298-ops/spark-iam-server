package com.github.sparkzxl.oauth.administration.shared.domain.model;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Collections;
import com.github.sparkzxl.oauth.sharedkernel.deployment.DeploymentContract;

import java.util.Arrays;

/**
 * 部署契约测试夹具。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-10
 */
public final class DeploymentContractTestSupport {

    private static final String INTERNAL_BASE_URI = "http://127.0.0.1:8701";

    private DeploymentContractTestSupport() {
    }

    /**
     * 构造 browser origin 派生 issuer 的部署契约。
     *
     * @param browserOrigin 浏览器 origin
     * @return 部署契约
     */
    public static DeploymentContract contract(String browserOrigin) {
        return new DeploymentContract(browserOrigin, INTERNAL_BASE_URI, browserOrigin + "/api");
    }

    /**
     * 构造登记在 browser origin、支持全部 v1 页面的默认前端表。
     *
     * @param browserOrigin 浏览器 origin
     * @return 前端登记表
     */
    public static InteractionFrontendRegistry registry(String browserOrigin) {
        return registry(contract(browserOrigin));
    }

    /**
     * 构造登记在部署契约 browser origin、支持全部 v1 页面的默认前端表。
     *
     * @param deploymentContract 部署契约
     * @return 前端登记表
     */
    public static InteractionFrontendRegistry registry(DeploymentContract deploymentContract) {
        return new InteractionFrontendRegistry(deploymentContract, "spark-user-web",
                Collections.singletonList(new InteractionFrontendRegistry.Frontend(
                        "spark-user-web", deploymentContract.browserOrigin(), "/tenant/{tenant}", "v1",
                        pagePaths(), true)));
    }

    private static Map<InteractionPage, String> pagePaths() {
        Map<InteractionPage, String> paths = new LinkedHashMap<>();
        for (InteractionPage page : InteractionPage.values()) {
            paths.put(page, "/auth/" + page.routeName());
        }
        return paths;
    }
}
