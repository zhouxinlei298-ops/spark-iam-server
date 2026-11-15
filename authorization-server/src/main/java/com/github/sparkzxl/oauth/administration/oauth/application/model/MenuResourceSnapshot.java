package com.github.sparkzxl.oauth.administration.oauth.application.model;

import java.time.LocalDateTime;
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
public class MenuResourceSnapshot {
    Long id;
    String code;
    String name;
    String type;
    Long menuId;
    String path;
    String describe;
    Boolean status;
    Boolean isDelete;
    Long createdBy;
    LocalDateTime createdAt;
    Long updatedBy;
    LocalDateTime updatedAt;
    String tenantId;
}
