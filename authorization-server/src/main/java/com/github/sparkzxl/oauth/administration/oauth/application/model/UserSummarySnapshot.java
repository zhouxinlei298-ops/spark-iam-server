package com.github.sparkzxl.oauth.administration.oauth.application.model;

import lombok.Value;
import lombok.Builder;

/**
 * 不可变的跨域读取快照，不包含持久化映射。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Value
@Builder
public class UserSummarySnapshot {
    Long id;
    String tenantId;
    String username;
    String name;
}
