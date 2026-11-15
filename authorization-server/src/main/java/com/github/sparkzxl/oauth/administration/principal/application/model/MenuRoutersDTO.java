package com.github.sparkzxl.oauth.administration.principal.application.model;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import lombok.Getter;
import lombok.Setter;

/**
 * <p>
 * 菜单路由查询请求
 * </p>
 * <p>
 * 显式表达菜单路由接口的应用 ID和角色 ID 集合，并捕获未知字段用于严格校验。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-27 00:00:00
 */
@Getter
@Setter
@ApiModel(value = "MenuRoutersDTO", description = "菜单路由查询请求")
public class MenuRoutersDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("应用 ID")
    private String appId;

    @ApiModelProperty("角色 ID 集合")
    private List<Long> roleIdList;

    private final Set<String> unexpectedFields = new LinkedHashSet<>();

    /**
     * 捕获未知请求字段
     *
     * @param name  字段名
     * @param value 字段值
     */
    @JsonAnySetter
    public void captureUnexpectedField(String name, Object value) {
        unexpectedFields.add(name);
    }

    /**
     * 判断是否存在未知请求字段
     *
     * @return 存在时返回 {@code true}
     */
    @JsonIgnore
    public boolean hasUnexpectedFields() {
        return !unexpectedFields.isEmpty();
    }
}
