package com.github.sparkzxl.oauth.administration.authentication.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.RoleRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Role;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantLoginPolicyRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantLoginPolicy;
import com.github.sparkzxl.oauth.administration.shared.contract.application.TenantLoginMethod;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * <p>
 * 租户登录策略初始化服务测试
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-27 09:50:00
 */
@ExtendWith(MockitoExtension.class)
class TenantLoginPolicyProvisionerTest {

    @Mock
    private TenantLoginPolicyRepository repository;
    @Mock
    private RoleRepository roleRepository;

    /**
     * 验证已有启用且未删除的最小角色时不会重复初始化。
     */
    @Test
    void provisionUsesOnlyActiveNonDeletedPublicRegistrationRole() throws Exception {
        when(repository.findActiveByTenantId("tenant-a")).thenReturn(Optional.of(new TenantLoginPolicy()));
        when(roleRepository.getOne(any(LambdaQueryWrapper.class), eq(false))).thenReturn(activeRole());

        boolean result = new TenantLoginPolicyProvisioner(repository, roleRepository)
                .provisionDefault("tenant-a");

        assertThat(result).isTrue();
        verify(roleRepository).getOne(any(LambdaQueryWrapper.class), eq(false));
        String source = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(
                "src/main/java/com/github/sparkzxl/oauth/administration/authentication/application/service/TenantLoginPolicyProvisioner.java")),
                java.nio.charset.StandardCharsets.UTF_8);
        assertThat(source)
                .contains(".eq(Role::getStatus, Boolean.TRUE)")
                .contains(".eq(Role::getIsDelete, Boolean.FALSE)");
    }

    /**
     * 验证新建租户默认同时启用密码与 Passkey 登录。
     */
    @Test
    void provisionSeedsPasswordAndPasskeyAsDefaultLoginMethods() {
        when(repository.findActiveByTenantId("tenant-a")).thenReturn(Optional.empty());
        when(repository.save(any(TenantLoginPolicy.class))).thenReturn(true);
        when(roleRepository.getOne(any(LambdaQueryWrapper.class), eq(false))).thenReturn(null);
        when(roleRepository.save(any(Role.class))).thenReturn(true);

        boolean result = new TenantLoginPolicyProvisioner(repository, roleRepository)
                .provisionDefault("tenant-a");

        assertThat(result).isTrue();
        ArgumentCaptor<TenantLoginPolicy> policyCaptor = ArgumentCaptor.forClass(TenantLoginPolicy.class);
        verify(repository).save(policyCaptor.capture());
        String allowedLoginMethods = policyCaptor.getValue().getAllowedLoginMethods();
        assertThat(allowedLoginMethods).isEqualTo("password,passkey");
        assertThat(policyCaptor.getValue().getRegistrationUserType()).isEqualTo("system");
        for (TenantLoginMethod method : TenantLoginMethod.parseCsv(allowedLoginMethods, true)) {
            assertThat(method.isLoginRuntimeEnabled())
                    .as("默认登录方式 %s 必须通过管理端保存校验", method.wireValue())
                    .isTrue();
        }
        ArgumentCaptor<Role> roleCaptor = ArgumentCaptor.forClass(Role.class);
        verify(roleRepository).save(roleCaptor.capture());
        assertThat(roleCaptor.getValue().getType()).isEqualTo("system");
        assertThat(roleCaptor.getValue().getCode()).isEqualTo("public_registration_user");
    }

    /**
     * 验证 master 租户初始化时公开注册默认使用管理用户类型。
     */
    @Test
    void provisionSeedsMasterRegistrationUserTypeForMasterTenant() {
        when(repository.findActiveByTenantId("master")).thenReturn(Optional.empty());
        when(repository.save(any(TenantLoginPolicy.class))).thenReturn(true);
        when(roleRepository.getOne(any(LambdaQueryWrapper.class), eq(false))).thenReturn(null);
        when(roleRepository.save(any(Role.class))).thenReturn(true);

        boolean result = new TenantLoginPolicyProvisioner(repository, roleRepository)
                .provisionDefault("master");

        assertThat(result).isTrue();
        ArgumentCaptor<TenantLoginPolicy> policyCaptor = ArgumentCaptor.forClass(TenantLoginPolicy.class);
        verify(repository).save(policyCaptor.capture());
        assertThat(policyCaptor.getValue().getRegistrationUserType()).isEqualTo("master");
        ArgumentCaptor<Role> roleCaptor = ArgumentCaptor.forClass(Role.class);
        verify(roleRepository).save(roleCaptor.capture());
        assertThat(roleCaptor.getValue().getType()).isEqualTo("master");
    }

    /**
     * 构造启用且未删除的自助注册角色。
     *
     * @return 角色实体
     */
    private static Role activeRole() {
        return new Role().setId(1L).setStatus(true).setIsDelete(false);
    }
}
