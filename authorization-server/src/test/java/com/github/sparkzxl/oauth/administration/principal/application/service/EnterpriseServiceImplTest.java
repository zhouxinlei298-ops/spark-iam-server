package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.github.sparkzxl.oauth.administration.platform.domain.model.ProtectedFieldCode;
import com.github.sparkzxl.oauth.administration.platform.domain.model.ProtectionOwnerType;
import com.github.sparkzxl.oauth.administration.principal.application.model.EnterpriseUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.domain.query.EnterpriseMemberQuery;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.AreaRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.EnterpriseRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRoleRelationRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Enterprise;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import com.github.sparkzxl.oauth.protection.application.port.UserCenterProtectionOperations;
import com.github.sparkzxl.oauth.protection.application.model.UserCenterWriteOutcome;
import com.github.sparkzxl.oauth.protection.application.port.ProtectedProjectionLifecycle;
import com.github.sparkzxl.protection.sdk.spring.ProtectedQueryCriteriaApplier;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionBusinessMutation;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionSaveCommand;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * <p>
 * 企业更新投影引导分支契约测试
 * </p>
 *
 * <p>锁定联系方式字段的保护写入路由：投影齐全走 update 掩码回传协议；
 * 空字段首次写入（缺投影）路由到 save 引导分支，显式清空编码同时抹除业务列与投影。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-28
 */
class EnterpriseServiceImplTest {

    private static final java.util.Set<String> ALL_CONTACT_CODES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            ProtectedFieldCode.ENTERPRISE_LEGAL_PERSON_ID_NUMBER,
            ProtectedFieldCode.ENTERPRISE_LEGAL_PERSON_PHONE,
            ProtectedFieldCode.ENTERPRISE_CONTACT_PHONE,
            ProtectedFieldCode.ENTERPRISE_CONTACT_EMAIL)));

    private final EnterpriseRepository enterpriseRepository = mock(EnterpriseRepository.class);
    private final UserCenterProtectionOperations ops = mock(UserCenterProtectionOperations.class);
    private final ProtectedProjectionLifecycle lifecycle = mock(ProtectedProjectionLifecycle.class);
    private final EnterpriseServiceImpl service = new EnterpriseServiceImpl(enterpriseRepository,
            mock(UserRepository.class), mock(AreaRepository.class), mock(UserRoleRelationRepository.class),
            mock(EnterpriseMemberQuery.class), ops,
            mock(ProtectedQueryCriteriaApplier.class), mock(CurrentTenantProvider.class), lifecycle);

    @BeforeAll
    static void initMybatisPlusMetadata() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, Enterprise.class);
    }

    @Test
    void updateRoutesToBootstrapWhenContactFieldLacksProjection() {
        when(enterpriseRepository.getById(1L)).thenReturn(new Enterprise().setId(1L).setTenantId("t1"));
        when(lifecycle.findFieldCodes("t1", ProtectionOwnerType.Code.ENTERPRISE, 1L)).thenReturn(Collections.emptySet());
        when(enterpriseRepository.updateById(any(Enterprise.class))).thenReturn(true);
        doAnswer(invocation -> {
            ProtectionBusinessMutation<ProtectionSaveCommand, Boolean> mutation = invocation.getArgument(3);
            return new UserCenterWriteOutcome<>(mutation.execute(mock(ProtectionSaveCommand.class)),
                    Collections.emptyMap());
        }).when(ops).save(any(), anyString(), anyLong(), any());

        assertThat(service.updateById(new EnterpriseUpdateDTO().setId(1L).setContactPhone("13900001234"))).isTrue();

        // 空字段首次写入走 save 引导分支并持久化；无清空指令不触碰投影删除
        verify(ops).save(any(), eq("t1"), eq(1L), any());
        verify(ops, never()).update(any(), anyString(), anyLong(), any(), any());
        verify(enterpriseRepository).updateById(any(Enterprise.class));
        verify(lifecycle, never()).delete(anyString(), anyString(), anyLong(), any());
    }

    @Test
    void updateKeepsProtectedPathWhenProjectionsComplete() {
        when(enterpriseRepository.getById(1L)).thenReturn(new Enterprise().setId(1L).setTenantId("t1"));
        when(lifecycle.findFieldCodes("t1", ProtectionOwnerType.Code.ENTERPRISE, 1L)).thenReturn(ALL_CONTACT_CODES);
        doReturn(new UserCenterWriteOutcome<>(Boolean.TRUE, Collections.emptyMap()))
                .when(ops).update(any(), anyString(), anyLong(), any(), any());

        assertThat(service.updateById(new EnterpriseUpdateDTO().setId(1L).setContactPhone("13900001234"))).isTrue();

        verify(ops).update(any(), eq("t1"), eq(1L), any(), any());
        verify(ops, never()).save(any(), anyString(), anyLong(), any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void bootstrapAppliesExplicitClearsToColumnsAndProjections() {
        when(enterpriseRepository.getById(1L)).thenReturn(new Enterprise().setId(1L).setTenantId("t1"));
        when(lifecycle.findFieldCodes("t1", ProtectionOwnerType.Code.ENTERPRISE, 1L)).thenReturn(Collections.emptySet());
        when(enterpriseRepository.updateById(any(Enterprise.class))).thenReturn(true);
        when(enterpriseRepository.update(any(LambdaUpdateWrapper.class))).thenReturn(true);
        doAnswer(invocation -> {
            ProtectionBusinessMutation<ProtectionSaveCommand, Boolean> mutation = invocation.getArgument(3);
            return new UserCenterWriteOutcome<>(mutation.execute(mock(ProtectionSaveCommand.class)),
                    Collections.emptyMap());
        }).when(ops).save(any(), anyString(), anyLong(), any());

        EnterpriseUpdateDTO dto = new EnterpriseUpdateDTO().setId(1L)
                .setContactPhone("13900001234")
                .setProtectedClearFieldCodes(Collections.singletonList(ProtectedFieldCode.ENTERPRISE_CONTACT_EMAIL));
        assertThat(service.updateById(dto)).isTrue();

        // 显式清空编码：引导分支同时抹除联系方式业务列并删除对应投影
        verify(enterpriseRepository).update(any(LambdaUpdateWrapper.class));
        verify(lifecycle).delete(eq("t1"), eq(ProtectionOwnerType.Code.ENTERPRISE), eq(1L),
                eq(Collections.singleton(ProtectedFieldCode.ENTERPRISE_CONTACT_EMAIL)));
    }
}
