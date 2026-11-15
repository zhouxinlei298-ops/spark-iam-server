package com.github.sparkzxl.oauth.architecture;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRoleRelationRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.query.EnterpriseMemberQuery;
import com.github.sparkzxl.oauth.administration.principal.domain.query.RbacMembershipQuery;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class UserRoleRelationRepositoryBoundaryTest {
    @Test
    void relationRepositoryOnlyReturnsItsOwnAggregate() {
        for (Method method : UserRoleRelationRepository.class.getDeclaredMethods()) {
            assertThat(method.getGenericReturnType().getTypeName()).contains("UserRoleRelation");
            assertThat(method.getName()).isIn("listByUserId", "listByUserIds", "listByUserIdsAndOrganizationId");
        }
    }

    @Test
    void membershipQueriesOnlyReturnFinalReadModelsWithoutPersistenceTypes() {
        for (Class<?> query : new Class<?>[]{RbacMembershipQuery.class, EnterpriseMemberQuery.class}) {
            for (Method method : query.getDeclaredMethods()) {
                assertThat(method.getGenericReturnType().getTypeName()).contains("Snapshot").doesNotContain(".infrastructure.");
            }
        }
        assertThat(Modifier.isFinal(com.github.sparkzxl.oauth.administration.principal.domain.model.MemberSnapshot.class.getModifiers())).isTrue();
    }
}
