package com.github.sparkzxl.oauth.administration.platform.application.blueprint;

import com.github.sparkzxl.iam.flow.FlowType;
import com.github.sparkzxl.iam.flow.blueprint.FixedFlowSteps;
import com.github.sparkzxl.iam.flow.blueprint.FlowSlot;
import com.github.sparkzxl.iam.flow.blueprint.FlowTypeBlueprint;
import com.github.sparkzxl.iam.flow.blueprint.FlowTypeBlueprintContributor;
import com.github.sparkzxl.iam.flow.graph.FlowActorId;
import com.github.sparkzxl.iam.flow.graph.FlowEndpointKind;
import com.github.sparkzxl.iam.flow.graph.FlowGraphIdentifier;
import java.util.*;

/**
 * <p>
 * Apollo 浏览器授权登录固定 Blueprint。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-05 10:00:00
 */
public final class BrowserFlowBlueprintContributor implements FlowTypeBlueprintContributor {

    public static final String AUTHORIZATION_ENTRY_ID = "authorization-entry";

    /**
     * 创建浏览器授权登录 Blueprint 贡献者。
     *
     * @param ssoEnabled 已忽略；SSO 属于授权端点内部实现，不投影为 Flow 节点
     */
    public BrowserFlowBlueprintContributor(boolean ssoEnabled) {
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FlowType flowType() {
        return FlowType.BROWSER;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FlowTypeBlueprint contribute() {
        return new FlowTypeBlueprint(flowType(), Collections.singletonList(
                FixedFlowSteps.endpointEntryStep(flowType(), AUTHORIZATION_ENTRY_ID,
                        "授权端点", FlowEndpointKind.AUTHORIZATION)),
                Collections.singletonList(FixedFlowSteps.successEdge(flowType(), AUTHORIZATION_ENTRY_ID,
                        FlowGraphIdentifier.slotNode("identity"))),
                Collections.singletonList(new FlowSlot("identity", FlowActorId.AUTH_SERVER, Collections.singleton(FlowType.BROWSER))));
    }
}
