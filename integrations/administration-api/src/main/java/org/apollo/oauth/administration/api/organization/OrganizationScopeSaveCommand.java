package org.apollo.oauth.administration.api.organization;

import java.io.Serializable;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 组织作用域保存命令对象。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrganizationScopeSaveCommand implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long organizationId;
    private String scopeType;
    private List<Long> scopeIds;
}
