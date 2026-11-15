package com.github.sparkzxl.oauth.administration.principal.application.service.query;

import com.github.sparkzxl.core.json.JsonUtils;
import java.util.Collections;
import com.github.sparkzxl.oauth.administration.principal.domain.query.RbacOrganizationCriteria;
import com.github.sparkzxl.oauth.administration.principal.domain.query.RbacOrganizationRoleCriteria;
import com.github.sparkzxl.oauth.administration.principal.domain.query.RbacOrganizationRoleStationCriteria;
import com.github.sparkzxl.oauth.administration.principal.domain.query.Rbac0Criteria;
import com.github.sparkzxl.oauth.administration.principal.domain.query.Rbac1Criteria;
import com.github.sparkzxl.oauth.administration.principal.domain.query.Rbac2Criteria;
import com.github.sparkzxl.oauth.administration.principal.domain.query.RbacDataCriteria;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 验证 RBAC 分页查询契约校验。
 *
 * @author zhouxinlei
 * @since 2026-10-22
 * @see RBACDataQueryValidator
 */
class RBACDataQueryValidatorTest {

    private final RBACDataQueryValidator validator = new RBACDataQueryValidator();

    @Test
    void allowsOneActivatedRbacBranch() {
        validator.validate(new RbacDataCriteria("RBAC0", Rbac0Criteria.builder()
                .organization(RbacOrganizationCriteria.builder().organizationId(1L).build())
                .build(), null, null));
        validator.validate(new RbacDataCriteria("RBAC1", null, Rbac1Criteria.builder()
                .organizationList(Collections.singletonList(RbacOrganizationRoleCriteria.builder()
                        .organization(organization(1L))
                        .build()))
                .build(), null));
        validator.validate(new RbacDataCriteria("RBAC2", null, null, Rbac2Criteria.builder()
                .dataList(Collections.singletonList(RbacOrganizationRoleStationCriteria.builder()
                        .organization(organization(1L))
                        .build()))
                .build()));
    }

    @Test
    void rejectsMultipleActivatedBranches() {
        Rbac0Criteria rbac0 = Rbac0Criteria.builder()
                .organization(organization(1L))
                .build();
        Rbac1Criteria rbac1 = Rbac1Criteria.builder()
                .organizationList(Collections.singletonList(RbacOrganizationRoleCriteria.builder()
                        .organization(organization(2L))
                        .build()))
                .build();
        RbacDataCriteria query = new RbacDataCriteria("RBAC1", rbac0, rbac1, null);
        assertThatThrownBy(() -> validator.validate(query))
                .hasMessageContaining("rbac0和rbac1");
    }

    @Test
    void allowsEmptyNonSelectedBranches() {
        RbacDataCriteria query = new RbacDataCriteria("RBAC0", Rbac0Criteria.builder()
                .organization(organization(1L))
                .build(), new Rbac1Criteria(), new Rbac2Criteria());

        assertThatCode(() -> validator.validate(query)).doesNotThrowAnyException();
    }

    @Test
    void allowsEmptyNonSelectedBranchFromJsonPayload() {
        RbacDataCriteria query = JsonUtils.getJson().toJavaObject(
                "{\"rbacModel\":\"RBAC0\",\"rbac0\":{\"organization\":{\"organizationId\":1}},"
                        + "\"rbac1\":{},\"rbac2\":{}}",
                RbacDataCriteria.class);

        assertThatCode(() -> validator.validate(query)).doesNotThrowAnyException();
    }

    @Test
    void rejectsEmptyMatchedBranch() {
        RbacDataCriteria query = new RbacDataCriteria("RBAC2", null, null, new Rbac2Criteria());
        assertThatThrownBy(() -> validator.validate(query))
                .hasMessageContaining("RBAC2");
    }

    @Test
    void acceptsLegacyQueryWithoutRbacCondition() {
        assertThatCode(() -> validator.validate(null)).doesNotThrowAnyException();
    }

    @Test
    void rejectsRoleAndStationWithoutOrganization() {
        RbacDataCriteria query = new RbacDataCriteria("RBAC2", null, null,
                Rbac2Criteria.builder().dataList(Collections.singletonList(
                        RbacOrganizationRoleStationCriteria.builder()
                                .roleIdList(Collections.singletonList(1L))
                                .stationIdList(Collections.singletonList(2L)).build())).build());
        assertThatThrownBy(() -> validator.validate(query)).hasMessageContaining("必须提供组织");
    }

    @Test
    void enforcesListSizeBoundary() {
        assertThatCode(() -> validator.validateListSize(Collections.nCopies(50, 1L)))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> validator.validateListSize(Collections.nCopies(51, 1L)))
                .hasMessageContaining("50");
    }

    @Test
    void rejectsWildcardNamesAndAllowsOrganizationNameAlone() {
        RbacDataCriteria query = new RbacDataCriteria("RBAC0", Rbac0Criteria.builder()
                .organization(RbacOrganizationCriteria.builder().organizationName("研发").build())
                .build(), null, null);
        assertThatCode(() -> validator.validate(query)).doesNotThrowAnyException();
        query.getRbac0().getOrganization().setOrganizationName("%");
        assertThatThrownBy(() -> validator.validate(query)).hasMessageContaining("模糊查询名称");

        query.getRbac0().getOrganization().setOrganizationName(
                String.join("", Collections.nCopies(51, "研")));
        assertThatThrownBy(() -> validator.validate(query)).hasMessageContaining("50字符");
    }

    private RbacOrganizationCriteria organization(Long id) {
        return RbacOrganizationCriteria.builder().organizationId(id).build();
    }

}
