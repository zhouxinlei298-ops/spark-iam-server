package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.oauth.administration.authentication.application.model.*;
import com.github.sparkzxl.oauth.administration.oauth.application.model.*;
import com.github.sparkzxl.oauth.administration.platform.application.model.*;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.*;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.*;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 管理权限、不可变位置和发布入队回归。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
class OssStorageManagementServiceTest {
    private final OssPlatformManagementAccess access = mock(OssPlatformManagementAccess.class);
    private final OssManagementRepository repository = mock(OssManagementRepository.class);
    private final OssManagementEnvironment environment = mock(OssManagementEnvironment.class);
    private final OssPublicationQueue queue = mock(OssPublicationQueue.class);
    private final OssPublicationCatalog catalog = mock(OssPublicationCatalog.class);
    private final OssStorageManagementService service =
            new OssStorageManagementService(access, repository, environment, queue, catalog);
    private final OssPublicationTargetDefinition target =
            new OssPublicationTargetDefinition("namespace", "DEFAULT_GROUP", "local")
                    .withScope(
                            new OssPublicationScope(
                                    2,
                                    "apollo-file",
                                    "ALL",
                                    java.util.Collections.emptyList(),
                                    java.util.Arrays.asList(1L)));

    @Test
    void bindingManagementPagePreservesTotalAndPageIdentity() {
        when(access.requiredActor()).thenReturn("42");
        Page<OssPurposeBindingCommand> rows = new Page<>(2, 10, 1001);
        OssPurposeBindingCommand command = new OssPurposeBindingCommand();
        command.setId(11L);
        command.setConfigId(1L);
        rows.setRecords(java.util.Collections.singletonList(command));
        when(repository.bindings(any(Page.class))).thenReturn(rows);
        Page<OssPurposeBindingVO> page = service.bindings(new Page<>(2, 10));
        assertThat(page.getTotal()).isEqualTo(1001);
        assertThat(page.getCurrent()).isEqualTo(2);
        assertThat(page.getRecords()).hasSize(1);
        verify(repository, times(1)).bindings(any(Page.class));
    }

    @Test
    void bindingManagementPageRejectsUnboundedSize() {
        when(access.requiredActor()).thenReturn("42");
        assertThatThrownBy(() -> service.bindings(new Page<>(1, 101)))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void targetIdentifiersRemainStringsBeyondJavascriptIntegerPrecision() {
        when(access.requiredActor()).thenReturn("42");
        when(environment.target()).thenReturn(target);
        OssPublicationTargetCommand c = new OssPublicationTargetCommand();
        c.setId(9007199254740993L);
        c.setConfigIds(java.util.Arrays.asList(9007199254740995L));
        c.setNamespaceId("namespace");
        c.setGroupName("DEFAULT_GROUP");
        c.setDataId("apollo-oss-config.yaml");
        when(catalog.list()).thenReturn(java.util.Collections.singletonList(c));
        OssPublicationTargetStatusVO status = service.targetStatuses().get(0);
        assertThat(status.getDefinition().getId()).isEqualTo("9007199254740993");
        assertThat(status.getDefinition().getConfigIds())
                .isEqualTo(java.util.Collections.singletonList("9007199254740995"));
    }

    @Test
    void standardPageUsesPaginationInterceptorAndTrimmedManagementQuery() {
        when(access.requiredActor()).thenReturn("42");
        Page<OssStorageDefinition> definitions = new Page<>(2, 10, 21);
        definitions.setRecords(java.util.Collections.singletonList(old()));
        when(repository.page(
                any(Page.class),
                argThat(
                        query ->
                                query != null
                                        && "备份".equals(query.getName())
                                        && "rustfs".equals(query.getClientType()))))
                .thenReturn(definitions);

        Page<OssStorageConfigVO> result =
                service.page(
                        new Page<>(2, 10),
                        new OssStorageConfigDTO().setName(" 备份 ").setClientType(" rustfs "));

        assertThat(result.getTotal()).isEqualTo(21L);
        assertThat(result.getRecords()).hasSize(1);
        assertThat(result.getRecords().get(0).getId()).isEqualTo("1");
        assertThat(result.getRecords().get(0).getCredentialsConfigured()).isTrue();
    }

    @Test
    void refreshRetainsIndependentVersionsForEveryTarget() {
        when(access.requiredActor()).thenReturn("42");
        OssPublicationTargetDefinition second =
                new OssPublicationTargetDefinition(
                        "namespace",
                        "DEFAULT_GROUP",
                        "apollo-oss-config-file.yaml",
                        "local")
                        .withScope(
                                new OssPublicationScope(
                                        3,
                                        "apollo-file",
                                        "ALL",
                                        java.util.Collections.emptyList(),
                                        java.util.Arrays.asList(1L)));
        when(catalog.enabledTargets()).thenReturn(java.util.Arrays.asList(target, second));
        when(queue.enqueue(eq(target), anyString(), eq("42")))
                .thenReturn(new OssPublicationReceipt(10, 9, "PENDING"));
        when(queue.enqueue(eq(second), anyString(), eq("42")))
                .thenReturn(new OssPublicationReceipt(11, 2, "PENDING"));
        OssPublicationReceipt receipt = service.refresh();
        assertThat(receipt.getTargets()).hasSize(2);
        assertThat(receipt.getTargets().get(0).getPublicationVersion()).isEqualTo(9L);
        assertThat(receipt.getTargets().get(1).getPublicationVersion()).isEqualTo(2L);
        verify(queue, times(1)).enqueue(eq(target), anyString(), eq("42"));
        verify(queue, times(1)).enqueue(eq(second), anyString(), eq("42"));
    }

    @Test
    void denialPrecedesAnyConfigurationAccess() {
        when(access.requiredActor()).thenThrow(new SecurityException());
        assertThatThrownBy(() ->
                service.page(new Page<>(1, 20), new OssStorageConfigDTO()))
                .isInstanceOf(SecurityException.class);
        assertThatThrownBy(() -> service.save(command())).isInstanceOf(SecurityException.class);
        assertThatThrownBy(service::refresh).isInstanceOf(SecurityException.class);
        verifyNoInteractions(repository, environment, queue);
    }

    @Test
    void creationAndRefreshUseSamePublicationQueue() {
        authorize();
        when(repository.dictionaryEnabled(OssOptionDictionaryEnum.PURPOSE.getType(), "BUSINESS_ATTACHMENT")).thenReturn(true);
        when(repository.dictionaryEnabled(OssOptionDictionaryEnum.CLIENT_TYPE.getType(), "rustfs")).thenReturn(true);
        service.save(command());
        service.refresh();
        verify(repository)
                .save(
                        argThat(
                                c ->
                                        c.getRevision() == 1
                                                && c.getLocationRevision() == 1
                                                && c.getVersion() == 0
                                                && c.getClientId().startsWith("oss-")),
                        eq("42"));
        verify(queue, times(2)).enqueue(eq(target), anyString(), eq("42"));
    }

    @Test
    void disabledPurposeRejectsNewConfiguration() {
        authorize();
        assertThatThrownBy(() -> service.save(command()))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(queue);
        verify(repository, never()).save(any(), any());
    }

    @Test
    void disabledClientTypeRejectsNewConfiguration() {
        authorize();
        when(repository.dictionaryEnabled(OssOptionDictionaryEnum.PURPOSE.getType(), "BUSINESS_ATTACHMENT"))
                .thenReturn(true);
        assertThatThrownBy(() -> service.save(command()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("供应商类型未启用");
        verifyNoInteractions(queue);
        verify(repository, never()).save(any(), any());
    }

    @Test
    void publishedLocationAndIdentityAreImmutable() {
        authorize();
        when(repository.find(1)).thenReturn(old());
        when(repository.referenced(1)).thenReturn(true);
        OssStorageChangeCommand command = command();
        command.setId(1L);
        command.setVersion(4);
        command.setBucketName("other-bucket");
        assertThatThrownBy(() -> service.save(command))
                .isInstanceOf(IllegalArgumentException.class);
        command.setBucketName("test-bucket");
        command.setClientId("another-client");
        command.setPurpose("AUDIT_ARCHIVE");
        service.save(command);
        verify(repository)
                .save(
                        argThat(
                                value ->
                                        "fixed-client".equals(value.getClientId())
                                                && "BUSINESS_ATTACHMENT"
                                                .equals(value.getPurpose())),
                        eq("42"));
        verify(queue).enqueue(eq(target), anyString(), eq("42"));
    }

    @Test
    void credentialRotationIncrementsConfigVersionAndPreservesPosition() {
        authorize();
        when(repository.find(1)).thenReturn(old());
        when(repository.referenced(1)).thenReturn(true);
        when(environment.saveCredentials("new-access", "new-secret"))
                .thenReturn("sealed:0123456789abcdef0123456789abcdef");
        OssStorageChangeCommand command = command();
        command.setId(1L);
        command.setVersion(4);
        command.setAccessKey("new-access");
        command.setSecretKey("new-secret");
        service.save(command);
        verify(repository)
                .save(
                        argThat(
                                c ->
                                        c.getRevision() == 8
                                                && c.getLocationRevision() == 2
                                                && c.getVersion() == 4
                                                && c.getSecretRef().startsWith("sealed:")),
                        eq("42"));
        verify(queue).enqueue(eq(target), anyString(), eq("42"));
    }

    @Test
    void addressFieldsAreTrimmedBeforeValidation() {
        authorize();
        when(repository.find(1)).thenReturn(old());
        OssStorageChangeCommand command = command();
        command.setId(1L);
        command.setVersion(4);
        // 粘贴带入的首尾空格与换行应在校验前去除，避免「存储地址非法」。
        command.setEndpoint("  http://10.11.21.222:9000  ");
        command.setDomain("  https://tzhy-gccg.zjnjzx.com/os\n");
        service.save(command);
        verify(repository)
                .save(
                        argThat(
                                c ->
                                        "http://10.11.21.222:9000".equals(c.getEndpoint())
                                                && "https://tzhy-gccg.zjnjzx.com/os".equals(c.getDomain())),
                        eq("42"));
    }

    @Test
    void referencedConfigurationCannotBeDeleted() {
        authorize();
        when(repository.find(1)).thenReturn(old());
        when(repository.referenced(1)).thenReturn(true);
        assertThatThrownBy(() -> service.delete(1)).isInstanceOf(IllegalArgumentException.class);
        verify(repository, never()).delete(anyLong());
        verifyNoInteractions(queue);
    }

    @Test
    void disabledPurposeDoesNotPreventExistingReadPolicyMaintenance() {
        authorize();
        when(repository.find(1)).thenReturn(old());
        OssStorageChangeCommand command = command();
        command.setId(1L);
        command.setVersion(4);
        command.setWriteEnabled(false);
        command.setReadEnabled(true);
        service.save(command);
        verify(repository, never()).dictionaryEnabled(anyString(), anyString());
        verify(repository).save(argThat(c -> c.isReadEnabled() && !c.isWriteEnabled()), eq("42"));
    }

    @Test
    void enabledBindingRequiresMatchingPurposeAndEnabledTarget() {
        authorize();
        when(repository.find(1)).thenReturn(old());
        OssPurposeBindingCommand binding = new OssPurposeBindingCommand();
        binding.setConfigId(1L);
        binding.setServiceCode("apollo-file");
        binding.setScopeType("TENANT");
        binding.setScopeId("tenant-a");
        binding.setPurpose("BUSINESS_ATTACHMENT");
        binding.setEnabled(true);
        assertThatThrownBy(() -> service.bind(binding))
                .isInstanceOf(IllegalArgumentException.class);
        binding.setEnabled(false);
        service.bind(binding);
        verify(repository).saveBinding(binding, "42");
    }

    @Test
    void auditBindingCannotReuseEarlierRevisionBucketVerification() {
        authorize();
        when(repository.find(1)).thenReturn(old("AUDIT_ARCHIVE"));
        when(repository.dictionaryEnabled(OssOptionDictionaryEnum.PURPOSE.getType(), "AUDIT_ARCHIVE")).thenReturn(true);
        OssPurposeBindingCommand binding = new OssPurposeBindingCommand();
        binding.setConfigId(1L);
        binding.setServiceCode("apollo-file");
        binding.setScopeType("TENANT");
        binding.setScopeId("tenant-a");
        binding.setPurpose("AUDIT_ARCHIVE");
        binding.setEnabled(true);
        assertThatThrownBy(() -> service.bind(binding))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("当前配置版本尚未通过私有桶验证");
        verify(repository).privateBucketVerified(1, 7);
        verify(repository, never()).saveBinding(any(), any());
        when(repository.privateBucketVerified(1, 7)).thenReturn(true);
        service.bind(binding);
        verify(repository).saveBinding(binding, "42");
    }

    @Test
    void attachmentAndPublicAssetBindingsDoNotRequirePrivateBucket() {
        authorize();
        for (String purpose : new String[]{"BUSINESS_ATTACHMENT", "PUBLIC_ASSET"}) {
            when(repository.find(1)).thenReturn(old(purpose));
            when(repository.dictionaryEnabled(OssOptionDictionaryEnum.PURPOSE.getType(), purpose)).thenReturn(true);
            OssPurposeBindingCommand binding = new OssPurposeBindingCommand();
            binding.setConfigId(1L);
            binding.setServiceCode("apollo-file");
            binding.setScopeType("TENANT");
            binding.setScopeId("tenant-a");
            binding.setPurpose(purpose);
            binding.setEnabled(true);
            service.bind(binding);
            verify(repository).saveBinding(binding, "42");
        }
        verify(repository, never()).privateBucketVerified(anyLong(), anyLong());
    }

    @Test
    void disabledBindingDeletionEnqueuesPublicationForItsService() {
        authorize();
        when(repository.deleteBinding(1, 4)).thenReturn("apollo-file");
        service.unbind(1, 4);
        verify(repository).deleteBinding(1, 4);
        verify(queue, times(1)).enqueue(eq(target), anyString(), eq("42"));
    }

    @Test
    void bindingDeletionFailureSkipsPublication() {
        authorize();
        when(repository.deleteBinding(1, 4))
                .thenThrow(new IllegalArgumentException("绑定已变化或仍处于启用状态"));
        assertThatThrownBy(() -> service.unbind(1, 4))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("绑定已变化或仍处于启用状态");
        verifyNoInteractions(queue);
    }

    private void authorize() {
        when(access.requiredActor()).thenReturn("42");
        when(environment.target()).thenReturn(target);
        // 消费服务启用口径与 targetOptions 同源（字典 ∪ 本进程身份）
        when(environment.targetOptions())
                .thenReturn(new OssPublicationTargetOptions(
                        java.util.Collections.singletonList("namespace"),
                        java.util.Collections.singletonList("DEFAULT_GROUP"),
                        java.util.Arrays.asList("apollo-file", "spark-iam-server"),
                        java.util.Collections.emptyList()));
        when(catalog.enabledTargets()).thenReturn(java.util.Collections.singletonList(target));
        when(catalog.forConfig(anyLong())).thenReturn(java.util.Collections.singletonList(target));
        when(catalog.forService("apollo-file"))
                .thenReturn(java.util.Collections.singletonList(target));
        when(repository.dictionaryEnabled(
                OssOptionDictionaryEnum.SERVICE.getType(), "apollo-file"))
                .thenReturn(true);
        when(repository.save(any(), any()))
                .thenAnswer(
                        call -> {
                            OssStorageDefinition value = call.getArgument(0);
                            return OssStorageDefinition.builder()
                                    .id(1L)
                                    .fileFormat(value.getFileFormat())
                                    .build();
                        });
        when(queue.enqueue(any(), anyString(), anyString()))
                .thenReturn(new OssPublicationReceipt(1, 1, "PENDING"));
    }

    private static OssStorageDefinition old() {
        return old("BUSINESS_ATTACHMENT");
    }

    private static OssStorageDefinition old(String purpose) {
        return OssStorageDefinition.builder()
                .id(1L)
                .clientId("fixed-client")
                .name("test")
                .purpose(purpose)
                .clientType("rustfs")
                .endpoint("http://127.0.0.1:9000")
                .bucketName("test-bucket")
                .objectPrefix("files/")
                .secretRef("sealed:0123456789abcdef0123456789abcdef")
                .revision(7)
                .locationRevision(2)
                .version(4)
                .writeEnabled(true)
                .readEnabled(true)
                .build();
    }

    private static OssStorageChangeCommand command() {
        OssStorageChangeCommand c = new OssStorageChangeCommand();
        c.setClientId("fixed-client");
        c.setName("test");
        c.setPurpose("BUSINESS_ATTACHMENT");
        c.setClientType("rustfs");
        c.setEndpoint("http://127.0.0.1:9000");
        c.setBucketName("test-bucket");
        c.setObjectPrefix("files/");
        c.setSecretRef("sealed:0123456789abcdef0123456789abcdef");
        c.setReadEnabled(true);
        c.setWriteEnabled(true);
        c.setFileFormat(java.util.Arrays.asList("pdf"));
        return c;
    }
}
