package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.github.sparkzxl.core.support.LoginExpireException;
import java.util.Collections;
import java.util.List;
import java.time.LocalDateTime;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserPageVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.ExtendedAttributeService;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.executor.RBACExecutorFactory;
import com.github.sparkzxl.oauth.administration.principal.application.model.PersonalInfo;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.PasswordBlockRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRoleRelationRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RBACData;
import com.github.sparkzxl.oauth.administration.principal.application.service.query.RBACDataPageAssemblerFactory;
import com.github.sparkzxl.oauth.administration.principal.application.service.query.UserPageEnhanceContext;
import com.github.sparkzxl.oauth.administration.principal.domain.query.RbacOrganizationCriteria;
import com.github.sparkzxl.oauth.administration.principal.domain.query.Rbac0Criteria;
import com.github.sparkzxl.oauth.administration.principal.domain.query.RbacDataCriteria;
import com.github.sparkzxl.oauth.administration.platform.application.service.UserProtectionService;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import com.github.sparkzxl.oauth.protection.application.port.UserCenterProtectionOperations;
import com.github.sparkzxl.oauth.protection.application.port.ProtectedProjectionLifecycle;
import com.github.sparkzxl.protection.sdk.spring.ProtectedQueryCriteriaApplier;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.same;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;

/**
 * 用户服务分页与身份自服务契约测试。
 *
 * <p>覆盖管理分页、RBAC 分页、查询条件与结果注入的独立开关、租户失败关闭以及个人资料边界。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-17
 * @see UserServiceImpl
 * @see UserServiceTestSupport
 */
class UserServiceImplTest {

    @org.junit.jupiter.api.BeforeAll
    static void initMybatisPlusMetadata() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, User.class);
    }

    private final UserProtectionService protection = mock(UserProtectionService.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final RBACExecutorFactory rbacExecutorFactory = mock(RBACExecutorFactory.class);
    private final UserRoleRelationRepository userRoleRelationRepository =
            mock(UserRoleRelationRepository.class);
    @SuppressWarnings("unchecked")
    private final ProtectedQueryCriteriaApplier<QueryWrapper<?>> criteriaApplier =
            mock(ProtectedQueryCriteriaApplier.class);
    private final CurrentTenantProvider currentTenantProvider = mock(CurrentTenantProvider.class);
    private final UserServiceImpl userService = UserServiceTestSupport.newUserService(userRepository,
            mock(ExtendedAttributeService.class), userRoleRelationRepository,
            mock(PasswordBlockRepository.class), rbacExecutorFactory,
            mock(UserCenterProtectionOperations.class), protection,
            criteriaApplier, currentTenantProvider,
            mock(ProtectedProjectionLifecycle.class));

    @Test
    void snapshotOnlyFailsWhenTenantIsMissing() {
        assertThatThrownBy(() -> userService.pageByRbac(new Page<>(),
                new UserDTO().setRbacDataEnabled(Boolean.TRUE)))
                .hasMessageContaining("租户不能为空");
        verify(userRepository, never()).page(any(Page.class), any(QueryWrapper.class));
    }

    @Test
    void rbacPageWithoutQueryOrSnapshotStillFailsWhenTenantIsMissing() {
        assertThatThrownBy(() -> userService.pageByRbac(new Page<>(), new UserDTO()))
                .hasMessageContaining("租户不能为空");
        verify(userRepository, never()).page(any(Page.class), any(QueryWrapper.class));
    }

    @Test
    void pageRejectsOversizedUserIdListBeforeQuery() {
        UserDTO userDto = new UserDTO().setUserIdList(Collections.nCopies(51, 1L));

        assertThatThrownBy(() -> userService.pageByManagement(new Page<>(), userDto))
                .hasMessageContaining("50");
        verifyNoInteractions(userRepository);
    }

    @Test
    void managementListLimitsTheDatabaseQueryBeforeReadingUsers() {
        when(userRepository.list(any(QueryWrapper.class))).thenAnswer(invocation -> {
            QueryWrapper<User> wrapper = invocation.getArgument(0);
            assertThat(wrapper.getSqlSegment()).endsWith("LIMIT 500");
            return Collections.emptyList();
        });

        assertThat(userService.listForManagement(new UserDTO())).isEmpty();

        verify(userRepository).list(any(QueryWrapper.class));
        verifyNoInteractions(rbacExecutorFactory);
    }

    @Test
    void completeListUsedByContactValidationKeepsItsOriginalQuery() {
        when(userRepository.list(any(QueryWrapper.class))).thenAnswer(invocation -> {
            QueryWrapper<User> wrapper = invocation.getArgument(0);
            assertThat(wrapper.getSqlSegment()).doesNotContain("LIMIT");
            return Collections.emptyList();
        });

        assertThat(userService.list(new UserDTO())).isEmpty();

        verify(userRepository).list(any(QueryWrapper.class));
    }

    @Test
    void personalInfoKeepsOnlyTheSessionProfileFieldsAndSkipsRbacLookup() {
        User user = new User()
                .setId(42L)
                .setUserCode("U-42")
                .setTenantId("master")
                .setUserType("master")
                .setUsername("admin")
                .setName("管理员")
                .setNickname("管理员")
                .setGender("男")
                .setBirthdate("2001-05-17")
                .setEmail("z***@163.com")
                .setEmailVerified(Boolean.FALSE)
                .setPhoneNumber("188****0664")
                .setPhoneNumberVerified(Boolean.FALSE)
                .setAvatar("https://cdn.example.com/avatar.png")
                .setAddress("{\"city\":\"杭州\"}")
                .setCreatedAt(LocalDateTime.of(2026, 1, 1, 8, 0, 0))
                .setRbacModel("RBAC")
                .setRbacModelName("标准模型")
                .setStatus(Boolean.TRUE)
                .setOrganizationId(9L)
                .setCreatedBy(1L)
                .setUpdatedBy(1L);
        when(userRepository.getByIdCache(42L)).thenReturn(user);

        PersonalInfo profile = userService.getPersonalInfo(42L);

        assertThat(profile.getId()).isEqualTo(42L);
        assertThat(profile.getUserCode()).isEqualTo("U-42");
        assertThat(profile.getTenantId()).isEqualTo("master");
        assertThat(profile.getUserType()).isEqualTo("master");
        assertThat(profile.getUserTypeName()).isEqualTo("管理用户");
        assertThat(profile.getUsername()).isEqualTo("admin");
        assertThat(profile.getName()).isEqualTo("管理员");
        assertThat(profile.getNickname()).isEqualTo("管理员");
        assertThat(profile.getGender()).isEqualTo("男");
        assertThat(profile.getBirthdate()).isEqualTo("2001-05-17");
        assertThat(profile.getEmail()).isEqualTo("z***@163.com");
        assertThat(profile.getEmailVerified()).isFalse();
        assertThat(profile.getPhoneNumber()).isEqualTo("188****0664");
        assertThat(profile.getPhoneNumberVerified()).isFalse();
        assertThat(profile.getAvatar())
                .hasSize(1)
                .first()
                .satisfies(model -> {
                    assertThat(model.getFileUrl()).isEqualTo("https://cdn.example.com/avatar.png");
                    assertThat(model.getAttachmentReference()).isNull();
                });
        assertThat(profile.getAddress()).isEqualTo("{\"city\":\"杭州\"}");
        assertThat(profile.getCreatedAt()).isEqualTo(LocalDateTime.of(2026, 1, 1, 8, 0, 0));
        verify(userRepository).getByIdCache(42L);
        verifyNoInteractions(rbacExecutorFactory);
    }

    @Test
    void personalInfoFailsClosedWhenTheUserDoesNotExist() {
        when(userRepository.getByIdCache(404L)).thenReturn(null);

        // 主体失效按登录过期处理：全局异常处理器据此返回 401 语义，BFF 不会初始化会话
        assertThatThrownBy(() -> userService.getPersonalInfo(404L))
                .isInstanceOf(LoginExpireException.class)
                .hasMessageContaining("登录用户不存在");

        verifyNoInteractions(rbacExecutorFactory);
    }

    @Test
    void personalInfoLeavesUserTypeNameBlankForUnregisteredType() {
        // 实体上的 userTypeName 不是表字段，读库后恒为空；名称只能由用户类型编码翻译得到
        when(userRepository.getByIdCache(43L)).thenReturn(new User().setId(43L).setTenantId("master").setUserType("unknown"));

        PersonalInfo profile = userService.getPersonalInfo(43L);

        assertThat(profile.getUserType()).isEqualTo("unknown");
        assertThat(profile.getUserTypeName()).isNull();
    }

    @Test
    void resetPasswordCarriesTrustedVersionAndReturnsOptimisticConflict() {
        when(userRepository.getByIdCache(42L)).thenReturn(new User().setId(42L).setVersion(7));
        when(userRepository.updateById(any(User.class))).thenReturn(false);
        assertThat(userService.resetPassword(new com.github.sparkzxl.oauth.administration.principal.application.model.UserResetPasswordDTO()
                .setId(42L).setPassword("new-test-password"))).isFalse();
        org.mockito.ArgumentCaptor<User> update=org.mockito.ArgumentCaptor.forClass(User.class);
        verify(userRepository).updateById(update.capture());
        assertThat(update.getValue().getId()).isEqualTo(42L);
        assertThat(update.getValue().getVersion()).isEqualTo(7);
    }

    @Test
    void forgotPasswordCarriesTrustedVersionAndReturnsOptimisticConflict() {
        // 051 评审修复：forgotPassword 服务层校验短信验证码，测试桩校验通过后走原链路。
        com.github.sparkzxl.oauth.iam.authorization.application.port.SmsCodeService smsCodeService =
                mock(com.github.sparkzxl.oauth.iam.authorization.application.port.SmsCodeService.class);
        when(smsCodeService.checkVerificationCode(eq("13800001111"), any(), any())).thenReturn(true);
        UserServiceImpl mfaAwareService = UserServiceTestSupport.newUserServiceWithSmsCode(userRepository,
                mock(ExtendedAttributeService.class), userRoleRelationRepository,
                mock(PasswordBlockRepository.class), rbacExecutorFactory,
                mock(UserCenterProtectionOperations.class), protection,
                criteriaApplier, currentTenantProvider,
                mock(ProtectedProjectionLifecycle.class), smsCodeService);
        when(protection.findActiveUsers("13800001111"))
                .thenReturn(Collections.singletonList(new User().setId(42L).setVersion(9)));
        when(userRepository.updateById(any(User.class))).thenReturn(false);
        assertThat(mfaAwareService.forgotPassword(new com.github.sparkzxl.oauth.administration.principal.application.model.ForgotPasswordDTO()
                .setPhoneNumber("13800001111").setPassword("new-test-password"))).isFalse();
        org.mockito.ArgumentCaptor<User> update=org.mockito.ArgumentCaptor.forClass(User.class);
        verify(userRepository).updateById(update.capture());
        assertThat(update.getValue().getId()).isEqualTo(42L);
        assertThat(update.getValue().getVersion()).isEqualTo(9);
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void normalPageKeepsCreatedAtOrderInsideWrapper() {
        when(userRepository.page(any(Page.class), any(QueryWrapper.class))).thenReturn(new Page<>());

        userService.pageByManagement(new Page<>(), new UserDTO());

        ArgumentCaptor<QueryWrapper<User>> wrapperCaptor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(userRepository).page(any(Page.class), wrapperCaptor.capture());
        assertThat(wrapperCaptor.getValue().getSqlSegment()).endsWith("ORDER BY created_at DESC");
        verifyNoInteractions(currentTenantProvider);
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void rbacPageLeavesOrderingToMapperXml() {
        RbacDataCriteria rbacDataQuery = RbacDataCriteria.builder()
                .rbacModel("RBAC0")
                .rbac0(Rbac0Criteria.builder()
                        .organization(RbacOrganizationCriteria.builder().organizationId(9L).build())
                        .build())
                .build();
        UserDTO userDto = new UserDTO();
        userDto.setRbacDataQuery(rbacDataQuery);
        userDto.setRbacDataEnabled(Boolean.TRUE);
        when(currentTenantProvider.currentTenantId()).thenReturn("tenant-1");
        when(userRepository.pageByRbac(any(Page.class), any(QueryWrapper.class),
                any(RbacDataCriteria.class), any(String.class))).thenReturn(new Page<>());

        userService.pageByRbac(new Page<>(), userDto);

        ArgumentCaptor<QueryWrapper<User>> wrapperCaptor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(userRepository).pageByRbac(any(Page.class), wrapperCaptor.capture(),
                any(RbacDataCriteria.class), any(String.class));
        assertThat(wrapperCaptor.getValue().getSqlSegment()).doesNotContain("ORDER BY");
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void rbacPageWithoutQueryUsesOrdinaryPageAndInjectsResultWhenEnabled() {
        when(currentTenantProvider.currentTenantId()).thenReturn("tenant-1");
        RBACDataPageAssemblerFactory assemblerFactory = mock(RBACDataPageAssemblerFactory.class);
        UserServiceImpl rbacUserService = UserServiceTestSupport.newUserService(userRepository,
                mock(ExtendedAttributeService.class), userRoleRelationRepository,
                mock(PasswordBlockRepository.class), rbacExecutorFactory,
                mock(UserCenterProtectionOperations.class), protection,
                criteriaApplier, currentTenantProvider,
                mock(ProtectedProjectionLifecycle.class), assemblerFactory);
        User user = new User().setId(31L).setRbacModel("RBAC0");
        Page<User> userPage = new Page<>();
        userPage.setRecords(Collections.singletonList(user));
        when(userRepository.page(any(Page.class), any(QueryWrapper.class))).thenReturn(userPage);
        when(userRoleRelationRepository.listByUserIds(anyList())).thenReturn(Collections.emptyList());
        doAnswer(invocation -> {
            List<UserPageVO> records = invocation.getArgument(0);
            records.get(0).setRbacData(new RBACData());
            return null;
        }).when(assemblerFactory).assemble(anyList(), any(UserPageEnhanceContext.class));

        UserDTO userDto = new UserDTO();
        userDto.setRbacDataEnabled(Boolean.TRUE);
        Page<UserPageVO> result = rbacUserService.pageByRbac(new Page<>(), userDto);

        assertThat(result.getRecords()).hasSize(1);
        assertThat(result.getRecords().get(0).getRbacData()).isNotNull();
        ArgumentCaptor<QueryWrapper<User>> wrapperCaptor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(userRepository).page(any(Page.class), wrapperCaptor.capture());
        assertThat(wrapperCaptor.getValue().getSqlSegment())
                .contains("tenant_id = #{ew.paramNameValuePairs.MPGENVAL1}")
                .endsWith("ORDER BY created_at DESC");
        verify(userRepository, never()).pageByRbac(any(Page.class), any(QueryWrapper.class),
                any(RbacDataCriteria.class), any());
        verify(assemblerFactory).assemble(anyList(), any(UserPageEnhanceContext.class));
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void rbacQueryFiltersWithoutRequiringResultSnapshot() {
        RbacDataCriteria rbacDataQuery = RbacDataCriteria.builder()
                .rbacModel("RBAC0")
                .rbac0(Rbac0Criteria.builder()
                        .organization(RbacOrganizationCriteria.builder().organizationId(9L).build())
                        .build())
                .build();
        UserDTO userDto = new UserDTO();
        userDto.setRbacDataQuery(rbacDataQuery);
        when(currentTenantProvider.currentTenantId()).thenReturn("tenant-1");
        when(userRepository.pageByRbac(any(Page.class), any(QueryWrapper.class),
                any(RbacDataCriteria.class), any(String.class))).thenReturn(new Page<>());

        Page<UserPageVO> result = userService.pageByRbac(new Page<>(), userDto);

        assertThat(result.getRecords()).isEmpty();
        verify(userRepository).pageByRbac(any(Page.class), any(QueryWrapper.class),
                any(RbacDataCriteria.class), any(String.class));
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void rbacPageCoversIndependentQueryAndResultSwitchCombinations() {
        assertThatThrownBy(() -> userService.pageByManagement(new Page<>(),
                new UserDTO().setRbacDataQuery(rbac0Query())))
                .hasMessageContaining("管理分页不支持RBAC查询条件");
        assertThatThrownBy(() -> userService.pageByManagement(new Page<>(),
                new UserDTO().setRbacDataEnabled(Boolean.TRUE)))
                .hasMessageContaining("管理分页不支持返回RBAC数据");

        RBACDataPageAssemblerFactory assemblerFactory = mock(RBACDataPageAssemblerFactory.class);
        UserServiceImpl rbacUserService = UserServiceTestSupport.newUserService(userRepository,
                mock(ExtendedAttributeService.class), userRoleRelationRepository,
                mock(PasswordBlockRepository.class), rbacExecutorFactory,
                mock(UserCenterProtectionOperations.class), protection,
                criteriaApplier, currentTenantProvider,
                mock(ProtectedProjectionLifecycle.class), assemblerFactory);
        stubRelationSnapshot();
        when(currentTenantProvider.currentTenantId()).thenReturn("tenant-1");
        RbacDataCriteria query = rbac0Query();
        when(userRepository.pageByRbac(any(Page.class), any(QueryWrapper.class),
                same(query), eq("tenant-1"))).thenReturn(singleUserPage());
        when(userRepository.page(any(Page.class), any(QueryWrapper.class)))
                .thenReturn(singleUserPage());
        doAnswer(invocation -> {
            List<UserPageVO> records = invocation.getArgument(0);
            records.get(0).setRbacData(new RBACData());
            return null;
        }).when(assemblerFactory).assemble(anyList(), any(UserPageEnhanceContext.class));

        UserDTO queryAndSnapshot = new UserDTO().setRbacDataQuery(query)
                .setRbacDataEnabled(Boolean.TRUE);
        Page<UserPageVO> queryAndSnapshotResult =
                rbacUserService.pageByRbac(new Page<>(), queryAndSnapshot);
        assertThat(queryAndSnapshotResult.getRecords().get(0).getRbacData()).isNotNull();
        verify(userRepository, times(1)).pageByRbac(any(Page.class), any(QueryWrapper.class),
                same(query), eq("tenant-1"));

        UserDTO queryOnly = new UserDTO().setRbacDataQuery(query);
        Page<UserPageVO> queryOnlyResult = rbacUserService.pageByRbac(new Page<>(), queryOnly);
        assertThat(queryOnlyResult.getRecords().get(0).getRbacData()).isNull();
        verify(userRepository, times(2)).pageByRbac(any(Page.class), any(QueryWrapper.class),
                same(query), eq("tenant-1"));

        UserDTO snapshotOnly = new UserDTO().setRbacDataEnabled(Boolean.TRUE);
        Page<UserPageVO> snapshotOnlyResult =
                rbacUserService.pageByRbac(new Page<>(), snapshotOnly);
        assertThat(snapshotOnlyResult.getRecords().get(0).getRbacData()).isNotNull();
        verify(userRepository, times(1)).page(any(Page.class), any(QueryWrapper.class));

        UserDTO neither = new UserDTO();
        Page<UserPageVO> neitherResult = rbacUserService.pageByRbac(new Page<>(), neither);
        assertThat(neitherResult.getRecords().get(0).getRbacData()).isNull();
        verify(userRepository, times(2)).page(any(Page.class), any(QueryWrapper.class));

        verify(assemblerFactory, times(2)).assemble(anyList(), any(UserPageEnhanceContext.class));
        verifyNoMoreInteractions(userRepository, assemblerFactory);
    }

    private RbacDataCriteria rbac0Query() {
        return RbacDataCriteria.builder()
                .rbacModel("RBAC0")
                .rbac0(Rbac0Criteria.builder()
                        .organization(RbacOrganizationCriteria.builder().organizationId(9L).build())
                        .build())
                .build();
    }

    private Page<User> singleUserPage() {
        Page<User> userPage = new Page<>();
        userPage.setRecords(Collections.singletonList(
                new User().setId(31L).setRbacModel("RBAC0")));
        return userPage;
    }

    private void stubRelationSnapshot() {
        when(userRoleRelationRepository.listByUserIds(anyList()))
                .thenReturn(Collections.emptyList());
    }

}
