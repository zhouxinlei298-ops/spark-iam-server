package com.github.sparkzxl.oauth.administration.principal.interfaces.operations;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.github.sparkzxl.integration.admin.api.principal.user.query.OrganizationQuery;
import com.github.sparkzxl.integration.admin.api.principal.user.query.RBAC0Query;
import com.github.sparkzxl.integration.admin.api.principal.user.query.RBACDataQuery;
import com.github.sparkzxl.integration.admin.api.principal.user.query.UserPageQuery;
import com.github.sparkzxl.integration.admin.api.principal.user.query.UserQuery;
import com.github.sparkzxl.integration.admin.api.principal.user.result.UserResult;
import com.github.sparkzxl.integration.admin.api.shared.paging.PageResult;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserPageVO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 用户批量安全读取 Administration 适配器测试。
 *
 * @author zhouxinlei
 * @since 2026-08-20
 * @see UserAdministrationOperationsDubboImpl
 */
@ExtendWith(MockitoExtension.class)
class UserAdministrationOperationsDubboImplTest {

    @Mock
    private UserService userService;

    private UserAdministrationOperationsDubboImpl operations;

    /**
     * 初始化用户 Administration 适配器。
     */
    @BeforeEach
    void setUp() {
        operations = new UserAdministrationOperationsDubboImpl(userService, org.mockito.Mockito.mock(com.github.sparkzxl.oauth.administration.platform.infrastructure.security.AdministrationDubboConsumerGuard.class));
    }

    /**
     * 验证批量用户读取只调用一次领域服务，且旧字段和显式字段均只携带掩码值。
     */
    @Test
    void listUsersUsesOneBatchCallAndDuplicatesOnlySafeMaskedValues() {
        UserVO first = new UserVO();
        first.setId(101L);
        first.setPhoneNumber("138****0001");
        first.setEmail("a***@example.com");
        first.setStatus(Boolean.TRUE);
        UserVO second = new UserVO();
        second.setId(102L);
        second.setPhoneNumber("139****0002");
        second.setEmail("b***@example.com");
        second.setStatus(Boolean.TRUE);
        when(userService.list(any(UserDTO.class))).thenReturn(Arrays.asList(first, second));

        UserQuery query = new UserQuery();
        query.setUserIdList(Arrays.asList(101L, 102L));
        List<UserResult> results = operations.listUsers(query);

        assertEquals(2, results.size());
        assertEquals("138****0001", results.get(0).getPhoneNumber());
        assertEquals("138****0001", results.get(0).getPhoneNumberMasked());
        assertEquals("a***@example.com", results.get(0).getEmail());
        assertEquals("a***@example.com", results.get(0).getEmailMasked());
        ArgumentCaptor<UserDTO> captor = ArgumentCaptor.forClass(UserDTO.class);
        verify(userService, times(1)).list(captor.capture());
        assertEquals(Arrays.asList(101L, 102L), captor.getValue().getUserIdList());
    }

    /**
     * 验证分页用户记录完整映射分页VO中的派生字段和审计字段。
     */
    @Test
    void pageUsersMapsOrganizationCountCreatedAtAndOtherPageFields() {
        LocalDateTime createdAt = LocalDateTime.of(2026, 9, 3, 10, 20, 30);
        Map<String, Object> customData = new LinkedHashMap<>();
        customData.put("department", "security");
        UserPageVO pageVo = new UserPageVO();
        pageVo.setId(201L);
        pageVo.setUsername("alice");
        pageVo.setStatus(Boolean.TRUE);
        pageVo.setOrganizationCount(3L);
        pageVo.setCreatedAt(createdAt);
        pageVo.setCustomData(customData);

        Page<UserPageVO> page = new Page<>(2, 10, 25);
        page.setRecords(Collections.singletonList(pageVo));
        when(userService.pageByRbac(any(Page.class), any(UserDTO.class))).thenReturn(page);

        PageResult<UserResult> result = operations.pageUsers(
                UserPageQuery.builder().current(2).size(10)
                        .rbacDataQuery(RBACDataQuery.builder()
                                .rbacModel("RBAC0")
                                .rbac0(RBAC0Query.builder()
                                        .organization(OrganizationQuery.builder().organizationId(9L).build())
                                        .build())
                                .build())
                        .rbacDataEnabled(Boolean.TRUE)
                        .build());

        assertEquals(25, result.getTotal());
        assertEquals(2, result.getCurrent());
        assertEquals(10, result.getSize());
        assertEquals(1, result.getRecords().size());
        UserResult user = result.getRecords().get(0);
        assertEquals(3L, user.getOrganizationCount());
        assertEquals(createdAt, user.getCreatedAt());
        assertEquals("启用", user.getStatusName());
        assertEquals(customData, user.getCustomData());
        ArgumentCaptor<UserDTO> dtoCaptor = ArgumentCaptor.forClass(UserDTO.class);
        verify(userService).pageByRbac(any(Page.class), dtoCaptor.capture());
        assertEquals("RBAC0", dtoCaptor.getValue().getRbacDataQuery().getRbacModel());
        assertEquals(9L, dtoCaptor.getValue().getRbacDataQuery()
                .getRbac0().getOrganization().getOrganizationId());
    }
}
