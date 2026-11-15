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
public class ClaimMapperSnapshot {
    Long id;
    String scopeCode;
    String claimName;
    String sourceType;
    String sourceExpr;
    String tokenTargets;
    Boolean consentRequired;
    Integer sortOrder;
    Boolean enabled;
}
