package com.github.sparkzxl.oauth.administration.principal.application.service.query;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserPageVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.UserRoleRelation;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证用户分页组织数量统计口径。
 *
 * @author zhouxinlei
 * @since 2026-10-22
 * @see OrganizationCountEnhancer
 */
class OrganizationCountEnhancerTest {

    private final OrganizationCountEnhancer enhancer = new OrganizationCountEnhancer();

    @Test
    void enterpriseUserCountsOnlyEnterpriseRelations() {
        UserPageVO user = user("enterprise", "RBAC1", null);
        enhancer.enhance(Collections.singletonList(user), context(
                relation(1L, 0L, "enterprise", "91"),
                relation(1L, 2L, "role", "9")));

        assertThat(user.getOrganizationCount()).isEqualTo(1L);
    }

    @Test
    void rbac0KeepsSingleOrganizationCount() {
        UserPageVO user = user("master", "RBAC0", 8L);
        enhancer.enhance(Collections.singletonList(user), context(relation(1L, 0L, "role", "9")));

        assertThat(user.getOrganizationCount()).isEqualTo(1L);
    }

    @Test
    void hierarchicalModelsCountDistinctNonEnterpriseOrganizations() {
        UserPageVO user = user("master", "RBAC1", 8L);
        enhancer.enhance(Collections.singletonList(user), context(
                relation(1L, 1L, "role", "9"),
                relation(1L, 1L, "station", "10"),
                relation(1L, 2L, "role", "11"),
                relation(1L, 0L, "enterprise", "91")));

        assertThat(user.getOrganizationCount()).isEqualTo(2L);
    }

    private UserPageVO user(String userType, String rbacModel, Long organizationId) {
        return new UserPageVO().setId(1L).setUserType(userType)
                .setRbacModel(rbacModel).setOrganizationId(organizationId);
    }

    private UserPageEnhanceContext context(UserRoleRelation... relations) {
        List<UserRoleRelation> relationList = Arrays.asList(relations);
        return new UserPageEnhanceContext(relationList,
                Collections.singletonMap(1L, relationList));
    }

    private UserRoleRelation relation(Long userId, Long organizationId, String type, String relationId) {
        return new UserRoleRelation().setUserId(userId).setOrganizationId(organizationId)
                .setRelationType(type).setRelationId(relationId);
    }
}
