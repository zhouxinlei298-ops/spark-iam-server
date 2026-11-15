package com.github.sparkzxl.oauth.administration.shared.domain.model;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 租户交互前端绑定快照。
 *
 * <p>该快照会被写入 Redis 供落点解析复用，因此必须可反序列化：保留无参构造与 setter，
 * 与 {@code PasskeyRpConfigurationSnapshot} 的缓存约定一致。业务代码仍通过全参构造创建快照，
 * 不依赖 setter 修改已发布状态。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-10
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class TenantFrontendBindingSnapshot implements Serializable {

    private static final long serialVersionUID = 1L;

    private String tenantId;
    private String frontendAppId;
    private TenantFrontendBindingStatus status;
    private Integer publishedVersion;
    private Integer version;
}
