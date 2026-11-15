package com.github.sparkzxl.oauth.administration.oauth.application.model;

import java.time.LocalDateTime;
import java.util.List;
import lombok.Value;
import lombok.Builder;
import lombok.Singular;

/**
 * 不可变的跨域读取快照，不包含持久化映射。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Value
@Builder
public class MenuSnapshot {
    Long id;
    String label;
    Long parentId;
    Integer sort;
    String code;
    String type;
    String typeName;
    String icon;
    String path;
    String position;
    String positionName;
    String action;
    boolean hidden;
    LocalDateTime createdAt;
    @Singular("api")
    List<MenuResourceSnapshot> apis;
    @Singular("button")
    List<MenuResourceSnapshot> buttons;
}
