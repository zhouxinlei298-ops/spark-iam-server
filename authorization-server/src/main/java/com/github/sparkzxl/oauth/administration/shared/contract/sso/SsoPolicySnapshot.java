package com.github.sparkzxl.oauth.administration.shared.contract.sso;

import lombok.Value;
import lombok.Builder;

/**
 * 不可变的 sso 策略覆盖快照，仅包含运行时合并策略所需字段。
 * <p>数据 owner: administration.authentication；consumer: IAM authorization。
 * 缺失行与读取失败由 Query 明确区分；本对象不提供默认值。
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Value
@Builder
public class SsoPolicySnapshot {
    Integer idleTimeoutSeconds;
    Integer maxLifetimeSeconds;
    Boolean enabled;
}
