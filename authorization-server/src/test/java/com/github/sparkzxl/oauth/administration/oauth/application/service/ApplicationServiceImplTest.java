package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationVO;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientPolicyRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientScopeRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientSecretRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationMfaRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationProtocolProfileRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationResourceRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationSecurityPolicyRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationScopeUserRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 应用服务展示出口测试：详情的 {@code appSecret} 必须经过读时门控（ADR-0018）；分页与列表不下发密钥、
 * 不查询哈希行，且为空的密钥字段不会出现在 JSON 中（列表场景的密钥只能通过附件下载获取）。
 *
 * @author zhouxinlei
 * @since 2026-12-09
 */
@ExtendWith(MockitoExtension.class)
class ApplicationServiceImplTest {

    @Mock
    private ApplicationRepository applicationRepository;
    @Mock
    private ApplicationProtocolProfileRepository applicationProtocolProfileRepository;
    @Mock
    private ApplicationClientRepository applicationClientRepository;
    @Mock
    private ApplicationClientSecretRepository applicationClientSecretRepository;
    @Mock
    private ApplicationMfaRepository applicationMfaRepository;
    @Mock
    private ApplicationResourceRepository applicationResourceRepository;
    @Mock
    private ApplicationClientScopeRepository applicationClientScopeRepository;
    @Mock
    private ApplicationClientPolicyRepository applicationClientPolicyRepository;
    @Mock
    private ApplicationScopeUserRepository applicationScopeUserRepository;
    @Mock
    private ApplicationProvisioningPolicy applicationProvisioningPolicy;
    @Mock
    private ApplicationClientFlowProvisioner tenantAuthenticationFlowProvisioner;
    @Mock
    private ApplicationClientAdmissionValidator applicationClientAdmissionValidator;
    @Mock
    private CurrentTenantProvider currentTenantProvider;
    @Mock
    private ApplicationClientSecretMirrorService secretMirrorService;
    @Mock
    private ApplicationSecurityPolicyRepository applicationSecurityPolicyRepository;

    private ApplicationServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ApplicationServiceImpl(applicationRepository, applicationProtocolProfileRepository,
                applicationClientRepository, applicationClientSecretRepository, applicationMfaRepository,
                applicationResourceRepository, applicationClientScopeRepository, applicationClientPolicyRepository,
                applicationScopeUserRepository, applicationProvisioningPolicy, tenantAuthenticationFlowProvisioner,
                applicationClientAdmissionValidator, currentTenantProvider, secretMirrorService,
                applicationSecurityPolicyRepository);
    }

    @Test
    void getByAppIdHandsTheDetailToTheDisplayGateExactlyOnce() {
        when(applicationRepository.getByAppId("server-app"))
                .thenReturn(application("server-app", "mirror-plaintext"));

        ApplicationVO detail = service.getByAppId("server-app");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ApplicationVO>> gate = ArgumentCaptor.forClass(List.class);
        verify(secretMirrorService, times(1)).applyDisplayGate(gate.capture());
        assertThat(gate.getValue()).hasSize(1);
        // 门控拿到的是转换后的同一个视图对象，且携带的是库内镜像原值（由门控决定是否置空）。
        assertThat(detail).isSameAs(gate.getValue().get(0));
        assertThat(detail.getAppId()).isEqualTo("server-app");
        assertThat(detail.getAppSecret()).isEqualTo("mirror-plaintext");
        verify(applicationRepository, times(1)).getByAppId("server-app");
    }

    @Test
    void getByAppIdPassesAMissingApplicationThroughTheGateWithoutFailing() {
        when(applicationRepository.getByAppId("missing")).thenReturn(null);

        assertThat(service.getByAppId("missing")).isNull();

        verify(secretMirrorService, times(1)).applyDisplayGate(any());
    }

    @Test
    void getByIdKeepsTheDetailGate() {
        // 按主键的详情出口与按应用标识的详情出口同一规则：经门控后可回显。
        when(applicationRepository.getById(1L)).thenReturn(application("server-app", "mirror-plaintext"));

        ApplicationVO detail = service.getById(1L);

        assertThat(detail.getAppSecret()).isEqualTo("mirror-plaintext");
        verify(secretMirrorService, times(1)).applyDisplayGate(any());
    }

    @Test
    void pageNeverHandsOutTheSecretAndDoesNotConsultTheDisplayGate() {
        Page<Application> stored = new Page<>(1, 10);
        stored.setRecords(Collections.singletonList(application("server-app", "mirror-plaintext")));
        when(applicationRepository.page(any(), any())).thenReturn(stored);

        Page<ApplicationVO> result = service.page(new Page<>(1, 10), new ApplicationDTO());

        // 分页不下发密钥（ADR-0018，2026-12-09 用户裁决）：列表场景只能通过附件下载获取，
        // 因此既不回显，也不再为列表去查哈希行；其余字段照常返回。
        assertThat(result.getRecords()).hasSize(1);
        assertThat(result.getRecords().get(0).getAppSecret()).isNull();
        assertThat(result.getRecords().get(0).getAppId()).isEqualTo("server-app");
        assertThat(result.getRecords().get(0).getAppName()).isEqualTo("应用");
        verify(secretMirrorService, never()).applyDisplayGate(any());
    }

    @Test
    void listNeverHandsOutTheSecretAndDoesNotConsultTheDisplayGate() {
        when(applicationRepository.list(any()))
                .thenReturn(Collections.singletonList(application("server-app", "mirror-plaintext")));

        List<ApplicationVO> result = service.list(new ApplicationDTO());

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getAppSecret()).isNull();
        assertThat(result.get(0).getAppName()).isEqualTo("应用");
        verify(secretMirrorService, never()).applyDisplayGate(any());
    }

    @Test
    void aBlankedSecretIsLeftOutOfTheJsonEntirely() throws Exception {
        ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();

        // 为空的密钥不序列化：分页与列表的响应里不会出现 appSecret 这个键，而不只是值被置空。
        ApplicationVO blanked = new ApplicationVO().setAppId("server-app").setStatus(true);
        ApplicationVO revealed = new ApplicationVO().setAppId("server-app").setStatus(true)
                .setAppSecret("mirror-plaintext");
        JsonNode blankedJson = mapper.readTree(mapper.writeValueAsString(blanked));
        JsonNode revealedJson = mapper.readTree(mapper.writeValueAsString(revealed));
        assertThat(blankedJson.has("appSecret")).isFalse();
        assertThat(blankedJson.has("appId")).isTrue();
        assertThat(revealedJson.get("appSecret").asText()).isEqualTo("mirror-plaintext");
    }

    private Application application(String appId, String appSecret) {
        return new Application().setId(1L).setAppId(appId).setTenantId("tenant-a").setAppType("server")
                .setAppName("应用").setStatus(true).setAppSecret(appSecret);
    }
}
