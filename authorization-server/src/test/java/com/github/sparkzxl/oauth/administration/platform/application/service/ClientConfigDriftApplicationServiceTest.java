package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.github.sparkzxl.cache.service.CacheService;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.oauth.application.service.ApplicationClientAdmissionValidator;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClient;
import com.github.sparkzxl.oauth.administration.platform.application.model.ClientConfigDriftApplyRequest;
import com.github.sparkzxl.oauth.administration.platform.application.model.ClientConfigDriftCategory;
import com.github.sparkzxl.oauth.administration.platform.application.model.ClientConfigDriftItem;
import com.github.sparkzxl.oauth.administration.platform.application.model.ClientConfigDriftPlan;
import com.github.sparkzxl.oauth.administration.platform.application.model.ClientConfigDriftScanResult;
import com.github.sparkzxl.oauth.administration.platform.application.model.ClientConfigDriftVerdict;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.TenantInfoRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantPasskeyConfigRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantInfo;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantPasskeyConfig;
import com.github.sparkzxl.oauth.administration.shared.domain.model.DeploymentIssuerAddresses;
import com.github.sparkzxl.oauth.administration.shared.domain.model.DeploymentContractTestSupport;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestLocalContextScope;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.PasskeyCredentialRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/**
 * <p>
 * 客户端配置漂移体检与修复测试
 * </p>
 * <p>
 * 固定判定复用、目标值派生、BLOCKED 分类、指纹核对与幂等（重复执行命中 0 变更）。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 00:00:00
 */
@ExtendWith(MockitoExtension.class)
class ClientConfigDriftApplicationServiceTest {

    private static final String TENANT = "tenant-a";
    private static final String APP_ID = "AP1";
    private static final String SERVER_ISSUER = "http://localhost:3000/api";

    @Mock
    private TenantInfoRepository tenantInfoRepository;
    @Mock
    private ApplicationRepository applicationRepository;
    @Mock
    private ApplicationClientRepository applicationClientRepository;
    @Mock
    private TenantPasskeyConfigRepository passkeyConfigRepository;
    @Mock
    private PasskeyCredentialRepository passkeyCredentialRepository;
    @Mock
    private ApplicationClientAdmissionValidator admissionValidator;
    @Mock
    private CacheService cacheService;

    private ClientConfigDriftApplicationService service;

    @BeforeEach
    void setUp() {
        service = new ClientConfigDriftApplicationService(tenantInfoRepository, applicationRepository,
                applicationClientRepository, passkeyConfigRepository,
                passkeyCredentialRepository, admissionValidator,
                addresses(SERVER_ISSUER), cacheService, new RequestLocalContextScope());
        lenient().when(tenantInfoRepository.list())
                .thenReturn(Collections.singletonList(new TenantInfo().setTenantId(TENANT).setStatus(true)));
        lenient().when(applicationRepository.list())
                .thenReturn(Collections.singletonList(application()));
        lenient().when(passkeyConfigRepository.findByTenantId(TENANT)).thenReturn(Optional.of(passkeyConfig()));
    }

    @Test
    void nonLoopbackHttpRedirectIsBlockedWithoutRewrite() {
        stubClient("http://spark-user-web.apollo-test.svc.cluster.local/api/bff/callback", null);
        when(admissionValidator.rejectionReason(any(Application.class), any(ApplicationClient.class)))
                .thenReturn(Optional.of("redirect URI must be an absolute URI without a fragment"));

        ClientConfigDriftScanResult result = service.scan();

        ClientConfigDriftItem item = redirectItem(result);
        assertEquals(ClientConfigDriftVerdict.BLOCKED, item.getVerdict());
        assertEquals(null, item.getTargetValue());
        assertThat(item.isAutoFixable()).isFalse();
        assertThat(item.getReason()).contains("需人工修正");
    }

    @Test
    void httpsRedirectToAnExternalDomainIsBlocked() {
        stubClient("https://external.example.net/callback", null);
        when(admissionValidator.rejectionReason(any(Application.class), any(ApplicationClient.class)))
                .thenReturn(Optional.of("redirect URI must be an absolute URI without a fragment"));

        ClientConfigDriftItem item = redirectItem(service.scan());

        assertEquals(ClientConfigDriftVerdict.BLOCKED, item.getVerdict());
        assertThat(item.getReason()).contains("客户端协议准入拒绝");
        assertThat(item.isAutoFixable()).isFalse();
        assertThat(item.getSuggestedAction()).contains("人工");
    }

    @Test
    void multipleRedirectUrisAreBlocked() {
        stubClient("http://localhost:3000/a,http://localhost:3000/b", null);
        when(admissionValidator.rejectionReason(any(Application.class), any(ApplicationClient.class)))
                .thenReturn(Optional.of("redirect URI must be an absolute URI without a fragment"));

        ClientConfigDriftItem item = redirectItem(service.scan());

        assertEquals(ClientConfigDriftVerdict.BLOCKED, item.getVerdict());
        assertThat(item.getReason()).contains("客户端协议准入拒绝");
    }

    @Test
    void alignedConfigurationProducesNoChangesAndApplyIsIdempotent() {
        stubClient("http://localhost:3000/api/bff/callback", null);
        when(admissionValidator.rejectionReason(any(Application.class), any(ApplicationClient.class)))
                .thenReturn(Optional.empty());

        ClientConfigDriftPlan plan = service.plan(null);

        assertThat(plan.getChanges()).isEmpty();
        assertThat(plan.getBlocked()).isEmpty();
        assertThat(service.scan().getItems())
                .allSatisfy(item -> assertThat(item.getSuggestedAction()).isNotBlank());
        assertEquals(0, service.apply(new ClientConfigDriftApplyRequest()
                .setFingerprint(plan.getFingerprint())).getAppliedCount());
    }

    @Test
    void applyRejectsAMismatchedFingerprint() {
        stubClient("http://spark-user-web.apollo-test.svc.cluster.local/api/bff/callback", null);
        when(admissionValidator.rejectionReason(any(Application.class), any(ApplicationClient.class)))
                .thenReturn(Optional.of("redirect URI must be an absolute URI without a fragment"));

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> service.apply(new ClientConfigDriftApplyRequest().setFingerprint("stale-fingerprint")));

        assertThat(exception.getMessage()).contains("指纹");
    }

    @Test
    void deploymentIssuerDriftIsReportedButNeverAutoFixable() {
        ClientConfigDriftApplicationService driftedService = new ClientConfigDriftApplicationService(
                tenantInfoRepository, applicationRepository, applicationClientRepository,
                passkeyConfigRepository, passkeyCredentialRepository,
                admissionValidator,
                addresses("https://iam.example.net"), cacheService, new RequestLocalContextScope());
        lenient().when(applicationRepository.list()).thenReturn(Collections.<Application>emptyList());

        ClientConfigDriftItem item = driftedService.scan().getItems().stream()
                .filter(candidate -> candidate.getCategory() == ClientConfigDriftCategory.DEPLOYMENT_ISSUER)
                .filter(candidate -> "https://iam.example.net".equals(candidate.getCurrentValue()))
                .findFirst().orElseThrow(IllegalStateException::new);

        assertEquals(ClientConfigDriftVerdict.DRIFT, item.getVerdict());
        assertThat(item.isAutoFixable()).isFalse();
        assertThat(item.getReason()).contains("Nacos");
        assertThat(item.getSuggestedAction()).contains("Nacos");
    }

    @Test
    void disabledPasskeyPlaceholderIsNotReportedAsDrift() {
        when(applicationRepository.list()).thenReturn(Collections.emptyList());
        when(passkeyConfigRepository.findByTenantId(TENANT)).thenReturn(Optional.of(passkeyPlaceholder()));

        List<ClientConfigDriftItem> passkeyItems = service.scan().getItems().stream()
                .filter(item -> item.getCategory() == ClientConfigDriftCategory.PASSKEY_RP)
                .collect(java.util.stream.Collectors.toList());

        assertThat(passkeyItems).isEmpty();
    }

    private void stubClient(String redirectUri, String logoutRedirectUri) {
        ApplicationClient client = new ApplicationClient()
                .setId(1L)
                .setTenantId(TENANT)
                .setAppId(APP_ID)
                .setAvailable(true)
                .setGrantTypes("authorization_code")
                .setResponseTypes("code")
                .setRedirectUri(redirectUri)
                .setLogoutRedirectUri(logoutRedirectUri)
                .setAutoApprove(false);
        lenient().when(applicationClientRepository.getByAppId(APP_ID)).thenReturn(client);
    }

    private ClientConfigDriftItem redirectItem(ClientConfigDriftScanResult result) {
        return result.getItems().stream()
                .filter(item -> item.getCategory() == ClientConfigDriftCategory.REDIRECT_URI)
                .filter(item -> "redirect_uri".equals(item.getField()))
                .findFirst().orElseThrow(IllegalStateException::new);
    }

    private static Application application() {
        Application application = new Application();
        application.setAppId(APP_ID);
        application.setTenantId(TENANT);
        application.setAppType("server");
        application.setStatus(true);
        return application;
    }

    private static TenantPasskeyConfig passkeyConfig() {
        return new TenantPasskeyConfig().setTenantId(TENANT).setEnabled(true)
                .setRpId("localhost").setOrigins("https://localhost:3000").setVersion(0);
    }

    private static TenantPasskeyConfig passkeyPlaceholder() {
        return new TenantPasskeyConfig().setTenantId(TENANT).setEnabled(false)
                .setRpId("").setOrigins("").setVersion(0);
    }

    private static DeploymentIssuerAddresses addresses(String sparkIamIssuer) {
        return new DeploymentIssuerAddresses(
                DeploymentContractTestSupport.contract("http://localhost:3000"), sparkIamIssuer);
    }

}
