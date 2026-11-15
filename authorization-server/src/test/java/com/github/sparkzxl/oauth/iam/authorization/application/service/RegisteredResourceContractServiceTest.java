package com.github.sparkzxl.oauth.iam.authorization.application.service;

import java.util.Map;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.shared.contract.application.RegisteredResourceContractEntry;
import com.github.sparkzxl.oauth.administration.shared.contract.application.RegisteredResourceContractQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.application.RegisteredResourceContractSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.when;

/**
 * 契约分发服务测试：契约与运行期准入同源，版本指纹确定性。
 */
@ExtendWith(MockitoExtension.class)
class RegisteredResourceContractServiceTest {

    private static final String APP_ID = "client-1";
    private static final String RESOURCE_A = "https://api.example.com/orders";
    private static final String RESOURCE_B = "https://api.example.com/billing";

    @Mock
    private RegisteredResourceContractQuery contractQuery;

    /** 受众策略端口替身：改写 policy 字段即可。 */
    private String policy = "required-resource";
    private final com.github.sparkzxl.oauth.administration.shared.contract.application.ProtocolPlaneAudiencePolicyReader
            policyReader = () -> policy;

    private RegisteredResourceContractService service;

    @BeforeEach
    void setUp() {
        service = new RegisteredResourceContractService(contractQuery, policyReader);
    }

    @Test
    void buildsDeterministicContractBodyFromSnapshot() {
        when(contractQuery.findContractByAppId(APP_ID)).thenReturn(Optional.of(snapshot(
                entry(RESOURCE_A, RESOURCE_A, "订单服务", 2L),
                entry(RESOURCE_B, "https://billing.example.com", null, 1L))));

        Map<String, Object> body = service.contract(APP_ID);

        assertEquals(APP_ID, body.get("client_id"));
        assertEquals("required-resource", body.get("audience_policy"));
        assertEquals(2, ((java.util.List<?>) body.get("resources")).size());
        String version = (String) body.get("contract_version");
        assertEquals(64, version.length(), "contract_version 是 SHA-256 十六进制摘要");

        Map<String, Object> again = service.contract(APP_ID);
        assertEquals(version, again.get("contract_version"), "同输入必须产出同指纹（ETag 语义）");
    }

    @Test
    void policyChangeChangesTheFingerprintWithoutBindingChange() {
        when(contractQuery.findContractByAppId(APP_ID)).thenReturn(Optional.of(snapshot(
                entry(RESOURCE_A, RESOURCE_A, null, 1L))));
        policy = "required-resource";
        String required = (String) service.contract(APP_ID).get("contract_version");
        policy = "pass-through";
        String passThrough = (String) service.contract(APP_ID).get("contract_version");

        assertEquals(passThrough, (String) service.contract(APP_ID).get("contract_version"));
        org.junit.jupiter.api.Assertions.assertNotEquals(required, passThrough,
                "受众策略参与指纹：策略切换必须让消费方感知契约变化");
    }

    @Test
    void emptyBindingAppIsAValidEmptyContract() {
        when(contractQuery.findContractByAppId(APP_ID)).thenReturn(Optional.of(snapshot()));

        Map<String, Object> body = service.contract(APP_ID);

        assertEquals(0, ((java.util.List<?>) body.get("resources")).size(),
                "0 绑定的合法应用下发空契约，而不是拒绝");
    }

    @Test
    void failClosedWhenSnapshotIsMissing() {
        when(contractQuery.findContractByAppId(APP_ID)).thenReturn(Optional.empty());

        assertNull(service.contract(APP_ID), "未登记/停用/非法配置不得部分下发");
        assertNull(service.contract(" "));
        assertNull(service.contract(null));
    }

    private RegisteredResourceContractSnapshot snapshot(RegisteredResourceContractEntry... entries) {
        return new RegisteredResourceContractSnapshot(APP_ID, "tenant-a", 3L,
                java.util.Arrays.asList(entries));
    }

    private RegisteredResourceContractEntry entry(String resource, String audience, String displayName,
                                                  long version) {
        return new RegisteredResourceContractEntry(resource, audience, displayName, version);
    }
}
