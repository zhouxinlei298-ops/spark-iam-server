package com.github.sparkzxl.oauth.iam.telemetry.application.model;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.LinkedHashSet;
import java.util.Set;
import lombok.Getter;
import lombok.Setter;

/**
 * <p>
 * BFF 租户切换安全审计事件命令
 * </p>
 * <p>
 * 显式声明内部审计 ingress 的最小字段合同，并捕获未知字段供应用服务严格拒绝。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-27 00:00:00
 */
@Getter
@Setter
@ApiModel(value = "BffTenantSwitchSecurityAuditEventCommand", description = "BFF 租户切换安全审计事件命令")
public class BffTenantSwitchSecurityAuditEventCommand implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("事件类型")
    @JsonProperty("event_type")
    private String eventType;

    @ApiModelProperty("事件结果")
    private String result;

    @ApiModelProperty("客户端 ID")
    @JsonProperty("client_id")
    private String clientId;

    @ApiModelProperty("操作者 opaque 引用")
    @JsonProperty("actor_ref")
    private String actorRef;

    @ApiModelProperty("来源租户 opaque 引用")
    @JsonProperty("source_tenant_ref")
    private String sourceTenantRef;

    @ApiModelProperty("目标租户 opaque 引用")
    @JsonProperty("target_tenant_ref")
    private String targetTenantRef;

    @ApiModelProperty("拒绝原因编码")
    @JsonProperty("reason_code")
    private String reasonCode;

    @ApiModelProperty("关联追踪 ID")
    @JsonProperty("correlation_id")
    private String correlationId;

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
