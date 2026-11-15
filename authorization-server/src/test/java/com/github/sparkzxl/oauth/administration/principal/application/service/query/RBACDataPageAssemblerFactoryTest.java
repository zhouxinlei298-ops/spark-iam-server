package com.github.sparkzxl.oauth.administration.principal.application.service.query;

import java.util.Arrays;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserPageVO;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.RBACModelEnum;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.same;
import static org.mockito.Mockito.when;

/**
 * 验证混合权限模型分页按用户模型分组装配。
 *
 * @author zhouxinlei
 * @since 2026-10-22
 * @see RBACDataPageAssemblerFactory
 */
class RBACDataPageAssemblerFactoryTest {

    @Test
    void groupsRecordsByEachUsersRbacModel() {
        RBACDataPageAssembler rbac0 = mock(RBACDataPageAssembler.class);
        RBACDataPageAssembler rbac1 = mock(RBACDataPageAssembler.class);
        when(rbac0.type()).thenReturn(RBACModelEnum.RBAC0);
        when(rbac1.type()).thenReturn(RBACModelEnum.RBAC1);
        RBACDataPageAssemblerFactory factory = new RBACDataPageAssemblerFactory(Arrays.asList(rbac0, rbac1));
        UserPageVO rbac0User = new UserPageVO().setRbacModel(RBACModelEnum.RBAC0.getCode());
        UserPageVO anotherRbac0User = new UserPageVO().setRbacModel(RBACModelEnum.RBAC0.getCode());
        UserPageVO rbac1User = new UserPageVO().setRbacModel(RBACModelEnum.RBAC1.getCode());
        UserPageEnhanceContext context = UserPageEnhanceContext.empty();

        factory.assemble(Arrays.asList(rbac0User, rbac1User, anotherRbac0User), context);

        org.mockito.ArgumentCaptor<List<UserPageVO>> rbac0Records =
                org.mockito.ArgumentCaptor.forClass(List.class);
        org.mockito.ArgumentCaptor<List<UserPageVO>> rbac1Records =
                org.mockito.ArgumentCaptor.forClass(List.class);
        verify(rbac0).assemble(rbac0Records.capture(), same(context));
        verify(rbac1).assemble(rbac1Records.capture(), same(context));
        assertThat(rbac0Records.getValue()).containsExactly(rbac0User, anotherRbac0User);
        assertThat(rbac1Records.getValue()).containsExactly(rbac1User);
    }
}
