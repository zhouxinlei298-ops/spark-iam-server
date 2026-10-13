package org.apollo.oauth.administration.api.identity;

import java.io.Serializable;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 组织角色岗位命令对象。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrganizationRoleStationCommand implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long organizationId;
    private List<Long> roleIdList;
    private List<Long> stationIdList;
}
