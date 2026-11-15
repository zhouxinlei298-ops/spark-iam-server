package com.github.sparkzxl.oauth.administration.principal.application.service.query;

import java.util.Arrays;
import java.util.Collections;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserPageVO;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRoleRelationRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.UserRoleRelation;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 验证分页关系快照整页只读取一次。
 *
 * @author zhouxinlei
 * @since 2026-10-22
 * @see UserPageRelationSnapshotLoader
 */
class UserPageRelationSnapshotLoaderTest {

    private final UserRoleRelationRepository repository = mock(UserRoleRelationRepository.class);
    private final UserPageRelationSnapshotLoader loader = new UserPageRelationSnapshotLoader(repository);

    @Test
    void loadsOnePageSnapshotAndGroupsByUser() {
        when(repository.listByUserIds(anyList())).thenReturn(Arrays.asList(
                relation(1L, 1L), relation(1L, 2L), relation(2L, 2L)));
        UserPageVO first = new UserPageVO().setId(1L);
        UserPageVO duplicate = new UserPageVO().setId(1L);
        UserPageVO second = new UserPageVO().setId(2L);

        UserPageEnhanceContext context = loader.load(Arrays.asList(first, duplicate, second));

        assertThat(context.relations()).hasSize(3);
        assertThat(context.getByUserId(1L)).hasSize(2);
        assertThat(context.getByUserId(2L)).hasSize(1);
        assertThat(context.getByUserId(404L)).isEmpty();
        verify(repository, times(1)).listByUserIds(anyList());
    }

    @Test
    void emptyPageSkipsDatabase() {
        UserPageEnhanceContext context = loader.load(Collections.emptyList());

        assertThat(context.relations()).isEmpty();
        verify(repository, times(0)).listByUserIds(anyList());
    }

    private UserRoleRelation relation(Long userId, Long organizationId) {
        return new UserRoleRelation().setUserId(userId).setOrganizationId(organizationId);
    }
}
