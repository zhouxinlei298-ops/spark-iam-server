package com.github.sparkzxl.oauth.administration.platform.application.blueprint;

import com.github.sparkzxl.iam.flow.FlowType;
import com.github.sparkzxl.iam.flow.blueprint.FixedFlowSteps;
import com.github.sparkzxl.iam.flow.blueprint.FlowSlot;
import com.github.sparkzxl.iam.flow.blueprint.FlowTypeBlueprint;
import com.github.sparkzxl.iam.flow.blueprint.FlowTypeBlueprintContributor;
import com.github.sparkzxl.iam.flow.graph.FlowActorId;
import com.github.sparkzxl.iam.flow.graph.FlowEndpointKind;
import com.github.sparkzxl.iam.flow.graph.FlowGraphIdentifier;
import java.util.Collections;

/**
 * <p>
 * Apollo 存量 Direct Grant 固定 Blueprint。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-05 10:00:00
 */
public final class DirectGrantFlowBlueprintContributor implements FlowTypeBlueprintContributor {

    /**
     * {@inheritDoc}
     */
    @Override
    public FlowType flowType() {
        return FlowType.DIRECT_GRANT;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FlowTypeBlueprint contribute() {
        return new FlowTypeBlueprint(flowType(), Collections.singletonList(
                FixedFlowSteps.endpointEntryStep(flowType(), "token-entry", "Token端点", FlowEndpointKind.TOKEN)),
                Collections.singletonList(FixedFlowSteps.successEdge(flowType(), "token-entry",
                        FlowGraphIdentifier.slotNode("identity"))),
                Collections.singletonList(new FlowSlot("identity", FlowActorId.AUTH_SERVER, Collections.singleton(FlowType.DIRECT_GRANT))));
    }
}
