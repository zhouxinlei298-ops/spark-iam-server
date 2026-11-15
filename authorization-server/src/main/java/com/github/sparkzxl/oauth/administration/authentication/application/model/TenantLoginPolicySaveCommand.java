package com.github.sparkzxl.oauth.administration.authentication.application.model;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.LinkedHashSet;
import java.util.Set;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * <p>
 * 租户登录策略保存命令
 * </p>
 * <p>
 * 承载租户管理端提交的策略字段，并记录反序列化时出现的外部未知字段。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-27 00:00:00
 */
@Getter
@Setter
@Accessors(chain = true)
@ApiModel(value = "TenantLoginPolicySaveCommand", description = "租户登录策略保存命令")
public class TenantLoginPolicySaveCommand implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("注册模式")
    private String registrationMode;

    @ApiModelProperty("允许登录方式，逗号分隔")
    private String allowedLoginMethods;

    @ApiModelProperty("允许注册方式，逗号分隔")
    private String registrationMethods;

    @ApiModelProperty("公开注册用户类型；留空时使用租户默认值")
    private String registrationUserType;

    @ApiModelProperty("是否允许密码重置")
    private Boolean passwordResetEnabled;

    @ApiModelProperty("允许密码重置验证方式，逗号分隔")
    private String passwordResetMethods;

    @ApiModelProperty("是否允许记住我")
    private Boolean rememberMeEnabled;

    @ApiModelProperty("记住我最长会话秒数")
    private Integer rememberMeMaxAgeSeconds;

    @ApiModelProperty("密码重置后是否撤销既有会话")
    private Boolean revokeSessionsAfterReset;

    @ApiModelProperty("乐观锁版本；新增时可为空")
    private Integer version;

    @JsonIgnore
    private final Set<String> unexpectedFields = new LinkedHashSet<>();

    /**
     * 记录未知请求字段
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
    public boolean hasUnexpectedFields() {
        return !unexpectedFields.isEmpty();
    }
}
