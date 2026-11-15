package com.github.sparkzxl.oauth.administration.platform.application.model;

import lombok.Data;

/**
 * 节点结果的系统路由元数据。
 *
 * @author zhouxinlei
 * @since 2026-09-26
 */
@Data
public class FlowGraphNodeRoutingVO {

    /**
     * 任务声明的语义结果。
     */
    private String outcome;

    /**
     * 路由指令：NEXT | TERMINATE | PROTOCOL_FAILURE。
     */
    private String routeDirective;

    /**
     * FlowGraphNodeRoutingVO构造器。
     *
     */
    public FlowGraphNodeRoutingVO() {
    }

    /**
     * FlowGraphNodeRoutingVO构造器。
     *
     * @param outcome        outcome参数
     * @param routeDirective routeDirective参数
     */
    public FlowGraphNodeRoutingVO(String outcome, String routeDirective) {
        this.outcome = outcome;
        this.routeDirective = routeDirective;
    }
}
