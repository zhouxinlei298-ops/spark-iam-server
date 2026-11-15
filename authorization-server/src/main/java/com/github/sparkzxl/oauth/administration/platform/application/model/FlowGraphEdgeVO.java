package com.github.sparkzxl.oauth.administration.platform.application.model;

import lombok.Data;

/**
 * 图结果边。
 *
 * @author zhouxinlei
 * @since 2026-08-04
 */
@Data
public class FlowGraphEdgeVO {
    private String id;
    private String sourceId;
    private String targetId;
    private String outcome;
    private String label;
    private Boolean defaultEdge;

    /**
     * NEXT | TERMINATE | PROTOCOL_FAILURE；旧数据可能为 null。
     */
    private String routeDirective;
}
