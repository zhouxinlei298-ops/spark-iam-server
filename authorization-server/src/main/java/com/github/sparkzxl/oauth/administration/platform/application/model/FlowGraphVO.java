package com.github.sparkzxl.oauth.administration.platform.application.model;

import java.util.List;
import lombok.Data;

/**
 * 管理面使用的脱敏 Flow 图定义。
 *
 * @author zhouxinlei
 * @since 2026-08-04
 */
@Data
public class FlowGraphVO {
    private String flowKey;
    private String flowType;
    private Integer version;
    private String status;
    private String source;
    private List<FlowGraphNodeVO> nodes;
    private List<FlowGraphEdgeVO> edges;
    /**
     * 显式组定义（FlowGroup/SUBFLOW）；无组时为空列表。
     */
    private List<FlowGraphGroupVO> groups;
    private Boolean valid;
    private List<String> diagnostics;
    /**
     * 图投影模式；默认管理图为 SIMPLIFIED，审计图可显式请求 RUNTIME。
     */
    private FlowGraphViewMode viewMode;
    /**
     * 简化前存储图中的完整边数量。
     */
    private Integer runtimeEdgeCount;
}
