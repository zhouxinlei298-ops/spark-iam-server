package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.github.sparkzxl.iam.flow.FlowType;
import com.github.sparkzxl.iam.flow.blueprint.FlowTypeBlueprint;
import com.github.sparkzxl.iam.flow.blueprint.FlowTypeBlueprintContributor;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * <p>
 * Apollo 运行时的 FlowType Blueprint 注册表。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-05 10:00:00
 */
@Component
public class FlowTypeBlueprintRegistry {

    private final Map<FlowType, FlowTypeBlueprint> blueprints;

    /**
     * 创建注册表。
     *
     * @param contributors 所有协议和 Apollo 本地贡献者
     */
    public FlowTypeBlueprintRegistry(List<FlowTypeBlueprintContributor> contributors) {
        Map<FlowType, FlowTypeBlueprint> values = new EnumMap<FlowType, FlowTypeBlueprint>(FlowType.class);
        if (contributors != null) {
            for (FlowTypeBlueprintContributor contributor : contributors) {
                if (contributor == null || contributor.flowType() == null) {
                    continue;
                }
                FlowTypeBlueprint previous = values.put(contributor.flowType(), contributor.contribute());
                if (previous != null) {
                    throw new IllegalStateException("重复的 FlowType Blueprint: " + contributor.flowType().value());
                }
            }
        }
        this.blueprints = Collections.unmodifiableMap(values);
    }

    /**
     * 查找类型对应的 Blueprint。
     *
     * @param flowType 数据库存储的 FlowType 值
     * @return Blueprint；未知类型返回 null
     */
    public FlowTypeBlueprint find(String flowType) {
        if (flowType == null || flowType.trim().isEmpty()) {
            return null;
        }
        try {
            return blueprints.get(FlowType.fromValue(flowType));
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }
}
