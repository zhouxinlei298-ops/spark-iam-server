package org.apollo.oauth.administration.api.organization;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 组织作用域结果。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrganizationScopeResult implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private Long organizationId;
    private String scopeType;
    private Long scopeId;
    private OrganizationResult organization;
}
