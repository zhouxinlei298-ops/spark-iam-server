package com.github.sparkzxl.oauth.administration.principal.interfaces.support;

import java.util.Collections;
import com.github.sparkzxl.integration.admin.api.principal.user.query.EnterpriseQuery;
import com.github.sparkzxl.integration.admin.api.principal.user.query.MatchMode;
import com.github.sparkzxl.integration.admin.api.principal.user.query.OrganizationQuery;
import com.github.sparkzxl.integration.admin.api.principal.user.query.OrganizationRoleQuery;
import com.github.sparkzxl.integration.admin.api.principal.user.query.OrganizationRoleStationQuery;
import com.github.sparkzxl.integration.admin.api.principal.user.query.RBAC0Query;
import com.github.sparkzxl.integration.admin.api.principal.user.query.RBAC1Query;
import com.github.sparkzxl.integration.admin.api.principal.user.query.RBAC2Query;
import com.github.sparkzxl.integration.admin.api.principal.user.query.RBACDataQuery;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证公开 RBAC 查询契约到 principal 内部模型的转换。
 *
 * @author zhouxinlei
 * @since 2026-10-22
 * @see RbacDataQueryAdapter
 */
class RbacDataQueryAdapterTest {

    @Test
    void mapsRbac0OrganizationAndEnterpriseFields() {
        com.github.sparkzxl.oauth.administration.principal.domain.query.RbacDataCriteria result =
                RbacDataQueryAdapter.toInternal(RBACDataQuery.builder()
                        .rbacModel("RBAC0")
                        .rbac0(RBAC0Query.builder()
                                .organization(OrganizationQuery.builder()
                                        .organizationId(10L)
                                        .organizationName("研发")
                                        .build())
                                .enterprise(EnterpriseQuery.builder()
                                        .socialCreditCode("CODE-A")
                                        .enterpriseName("甲企业")
                                        .build())
                                .roleIdList(Collections.singletonList(100L))
                                .stationIdList(Collections.singletonList(200L))
                                .build())
                        .build());

        assertThat(result.getRbacModel()).isEqualTo("RBAC0");
        assertThat(result.getRbac0().getOrganization().getOrganizationId()).isEqualTo(10L);
        assertThat(result.getRbac0().getOrganization().getOrganizationName()).isEqualTo("研发");
        assertThat(result.getRbac0().getEnterprise().getSocialCreditCode()).isEqualTo("CODE-A");
        assertThat(result.getRbac0().getEnterprise().getEnterpriseName()).isEqualTo("甲企业");
        assertThat(result.getRbac0().getRoleIdList()).containsExactly(100L);
        assertThat(result.getRbac0().getStationIdList()).containsExactly(200L);
    }

    @Test
    void mapsRbac1AndRbac2NestedGroupsAndMatchMode() {
        com.github.sparkzxl.oauth.administration.principal.domain.query.RbacDataCriteria result =
                RbacDataQueryAdapter.toInternal(RBACDataQuery.builder()
                        .rbacModel("RBAC2")
                        .rbac1(RBAC1Query.builder()
                                .organizationList(Collections.singletonList(OrganizationRoleQuery.builder()
                                        .organization(OrganizationQuery.builder().organizationId(10L).build())
                                        .roleIdList(Collections.singletonList(100L))
                                        .build()))
                                .organizationMatchMode(MatchMode.ALL)
                                .build())
                        .rbac2(RBAC2Query.builder()
                                .dataList(Collections.singletonList(OrganizationRoleStationQuery.builder()
                                        .organization(OrganizationQuery.builder().organizationId(20L).build())
                                        .roleIdList(Collections.singletonList(300L))
                                        .stationIdList(Collections.singletonList(400L))
                                        .build()))
                                .organizationMatchMode(MatchMode.ANY)
                                .build())
                        .build());

        assertThat(result.getRbac1().getOrganizationMatchMode())
                .isEqualTo(com.github.sparkzxl.oauth.administration.principal.domain.query.RbacMatchMode.ALL);
        assertThat(result.getRbac1().getOrganizationList().get(0).getOrganization().getOrganizationId())
                .isEqualTo(10L);
        assertThat(result.getRbac2().getOrganizationMatchMode())
                .isEqualTo(com.github.sparkzxl.oauth.administration.principal.domain.query.RbacMatchMode.ANY);
        assertThat(result.getRbac2().getDataList().get(0).getRoleIdList()).containsExactly(300L);
        assertThat(result.getRbac2().getDataList().get(0).getStationIdList()).containsExactly(400L);
    }

    @Test
    void nullPublicQueryMapsToNullInternalQuery() {
        assertThat(RbacDataQueryAdapter.toInternal(null)).isNull();
    }
}
