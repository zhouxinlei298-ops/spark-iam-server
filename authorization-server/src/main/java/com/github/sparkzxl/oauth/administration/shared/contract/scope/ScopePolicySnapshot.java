package com.github.sparkzxl.oauth.administration.shared.contract.scope;

import lombok.Value;
import lombok.Builder;

/**
 * 不可变的协议读取投影，不包含持久化状态或默认授权决策。
 * <p>data owner: administration.oauth；consumer: IAM authorization。
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Value
@Builder
public class ScopePolicySnapshot {
    String scopeCode;
    String scopeName;
    String description;
}
