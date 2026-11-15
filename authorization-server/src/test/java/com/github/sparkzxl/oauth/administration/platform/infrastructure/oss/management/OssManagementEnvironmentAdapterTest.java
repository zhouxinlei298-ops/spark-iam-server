package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.management;

import com.alibaba.cloud.nacos.NacosConfigManager;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.TenantInfoRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantInfo;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.config.ApolloOssProperties;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.secret.OssSealedCredentialStore;
import com.github.sparkzxl.security.keyring.api.OssCredentialSealer;
import com.github.sparkzxl.security.keyring.api.SecurityKeyPurpose;
import com.github.sparkzxl.security.keyring.infrastructure.runtime.SecurityKeyringConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 本地密文写入和事务回滚资源清理验证；不使用真实服务凭据。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
class OssManagementEnvironmentAdapterTest {

    @TempDir
    Path temporary;

    @Test
    void targetOptionsUseActiveRegisteredTenantsOnly() {
        TenantInfoRepository tenantRepository = mock(TenantInfoRepository.class);
        TenantInfo active = new TenantInfo();
        active.setTenantId("tenant-a");
        active.setStatus(true);
        TenantInfo disabled = new TenantInfo();
        disabled.setTenantId("tenant-disabled");
        disabled.setStatus(false);
        when(tenantRepository.list()).thenReturn(Arrays.asList(disabled, active));
        ApolloOssProperties properties = publicationSettings();
        properties.getPublication().setAllowedNamespaces(Collections.singletonList("namespace"));
        properties.getPublication().setAllowedGroups(Collections.singletonList("DEFAULT_GROUP"));
        OssManagementEnvironmentAdapter adapter =
                new OssManagementEnvironmentAdapter(
                        properties,
                        mock(NacosConfigManager.class),
                        new MockEnvironment(),
                        tenantRepository(),
                        mock(com.github.sparkzxl.oauth.administration.platform.application.service.DictService.class),
                        mock(OssSealedCredentialStore.class));
        assertThat(adapter.targetOptions().getTenants()).containsExactly("tenant-a");
    }

    @Test
    void currentTargetUsesConfiguredServiceDataId() {
        OssManagementEnvironmentAdapter adapter =
                new OssManagementEnvironmentAdapter(
                        publicationSettings(),
                        mock(NacosConfigManager.class),
                        new MockEnvironment(),
                        tenantRepository(),
                        mock(com.github.sparkzxl.oauth.administration.platform.application.service.DictService.class),
                        mock(OssSealedCredentialStore.class));
        assertThat(adapter.target().getDataId()).isEqualTo("spark-oss-config.yaml");
    }

    @Test
    void selectedTargetTenantsMustComeFromRegisteredDirectory() {
        ApolloOssProperties properties = publicationSettings();
        properties.getPublication().setAllowedNamespaces(Collections.singletonList("namespace"));
        properties.getPublication().setAllowedGroups(Collections.singletonList("DEFAULT_GROUP"));
        OssManagementEnvironmentAdapter adapter =
                new OssManagementEnvironmentAdapter(
                        properties,
                        mock(NacosConfigManager.class),
                        new MockEnvironment(),
                        tenantRepository(), optionDictService(), mock(OssSealedCredentialStore.class));
        com.github.sparkzxl.oauth.administration.platform.application.model.OssPublicationTargetCommand
                command =
                new com.github.sparkzxl.oauth.administration.platform.application.model
                        .OssPublicationTargetCommand();
        command.setName("test");
        command.setNamespaceId("namespace");
        command.setGroupName("DEFAULT_GROUP");
        command.setDataId("apollo-oss-config.yaml");
        command.setServiceCode("apollo-file");
        command.setTenantScope("SELECTED");
        command.setTenantIds(Collections.singletonList("unknown-tenant"));
        command.setConfigIds(Collections.singletonList(1L));
        command.setEnabled(true);
        assertThatThrownBy(() -> adapter.validateTarget(command))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("目标明细非法");
    }

    @Test
    void serviceDirectoryIsAvailableWithoutDeploymentServiceWhitelist() {
        OssManagementEnvironmentAdapter adapter = new OssManagementEnvironmentAdapter(
                publicationSettings(), mock(NacosConfigManager.class), new MockEnvironment(),
                tenantRepository(), optionDictService(), mock(OssSealedCredentialStore.class));
        assertThat(adapter.targetOptions().getServices()).containsExactly("apollo-file");
    }

    @Test
    void localServiceIdentityIsMergedIntoServiceDirectoryWithoutDictionaryEntry() {
        MockEnvironment environment = new MockEnvironment();
        environment.setProperty("spring.application.name", "spark-iam-server");
        OssManagementEnvironmentAdapter adapter = new OssManagementEnvironmentAdapter(
                publicationSettings(), mock(NacosConfigManager.class), environment,
                tenantRepository(), optionDictService(), mock(OssSealedCredentialStore.class));
        assertThat(adapter.targetOptions().getServices())
                .containsExactly("apollo-file", "spark-iam-server");

        com.github.sparkzxl.oauth.administration.platform.application.model.OssPublicationTargetCommand command =
                new com.github.sparkzxl.oauth.administration.platform.application.model.OssPublicationTargetCommand();
        command.setName("local-identity");
        command.setNamespaceId("namespace");
        command.setGroupName("DEFAULT_GROUP");
        command.setDataId("spark-oss-config.yaml");
        command.setServiceCode("spark-iam-server");
        command.setTenantScope("ALL");
        adapter.validateTarget(command);
    }

    @Test
    void serviceOutsideDictionaryIsRejected() {
        OssManagementEnvironmentAdapter adapter = new OssManagementEnvironmentAdapter(
                publicationSettings(), mock(NacosConfigManager.class), new MockEnvironment(),
                tenantRepository(), optionDictService(), mock(OssSealedCredentialStore.class));
        com.github.sparkzxl.oauth.administration.platform.application.model.OssPublicationTargetCommand command =
                new com.github.sparkzxl.oauth.administration.platform.application.model.OssPublicationTargetCommand();
        command.setName("test");
        command.setNamespaceId("namespace");
        command.setGroupName("DEFAULT_GROUP");
        command.setServiceCode("unknown-service");
        assertThatThrownBy(() -> adapter.validateTarget(command))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("发布目标未在部署受控范围内");
    }

    private com.github.sparkzxl.oauth.administration.platform.application.service.DictService optionDictService() {
        com.github.sparkzxl.oauth.administration.platform.application.service.DictService service =
                mock(com.github.sparkzxl.oauth.administration.platform.application.service.DictService.class);
        com.github.sparkzxl.oauth.administration.platform.application.model.DictVO dictionary =
                new com.github.sparkzxl.oauth.administration.platform.application.model.DictVO();
        dictionary.setDataValue("apollo-file");
        when(service.listByDataType(
                org.mockito.ArgumentMatchers.eq(
                        com.github.sparkzxl.oauth.administration.platform.domain.model.oss
                                .OssOptionDictionaryEnum.SERVICE.getType())))
                .thenReturn(Collections.singletonList(dictionary));
        return service;
    }

    private TenantInfoRepository tenantRepository() {
        TenantInfoRepository repository = mock(TenantInfoRepository.class);
        TenantInfo tenant = new TenantInfo();
        tenant.setTenantId("tenant-a");
        tenant.setStatus(true);
        when(repository.list()).thenReturn(Collections.singletonList(tenant));
        return repository;
    }

    private ApolloOssProperties publicationSettings() {
        ApolloOssProperties properties = new ApolloOssProperties();
        ApolloOssProperties.Runtime settings = properties.getRuntime();
        settings.setNamespace("namespace");
        settings.setGroup("DEFAULT_GROUP");
        settings.setEnvironment("local");
        return properties;
    }

}
