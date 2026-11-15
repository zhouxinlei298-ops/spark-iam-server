package com.github.sparkzxl.oauth.administration.shared.contract.flow;

import lombok.Value;

/**
 * 不可变 Flow 选择；data owner: authentication（租户）/ oauth（客户端）；consumer: IAM authorization。
 * 仅承载选择模式和自定义键，不把缺失记录解释为可用默认流程。
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Value
public class FlowSelectionSnapshot {
    String selectionMode;
    String customFlowKey;
}
