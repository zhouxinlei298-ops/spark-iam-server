package com.github.sparkzxl.oauth.administration.platform.infrastructure.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * <p>
 * 图查询接口要求客户端显式声明当前图契约版本。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-08 14:01:15
 */
@ResponseStatus(HttpStatus.CONFLICT)
public final class FlowGraphContractUpgradeRequiredException extends RuntimeException {

    public static final String CODE = "FLOW_GRAPH_CONTRACT_UPGRADE_REQUIRED";

    /**
     * FlowGraphContractUpgradeRequiredException构造器。
     *
     */
    public FlowGraphContractUpgradeRequiredException() {
        super("页面版本已更新，请刷新");
    }
}
