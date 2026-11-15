package com.github.sparkzxl.oauth.iam.authorization.application.service;

import java.util.Arrays;
import java.util.Collections;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationMfaPolicySnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.application.LoginPolicySnapshot;
import com.github.sparkzxl.oauth.iam.authorization.application.service.ApplicationLoginInteractionPolicyResolver;
import com.github.sparkzxl.oauth.iam.authorization.application.model.LoginInteractionVO;
import com.github.sparkzxl.oauth.sharedkernel.application.ApplicationId;
import com.github.sparkzxl.oauth.sharedkernel.identity.TenantId;
import com.github.sparkzxl.oauth.sharedkernel.mfa.MfaTriggerModeEnum;
import com.github.sparkzxl.oauth.sharedkernel.mfa.MfaTypeEnum;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 应用登录交互策略解析器测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class ApplicationLoginInteractionPolicyResolverTest {

    private final ApplicationLoginInteractionPolicyResolver resolver = new ApplicationLoginInteractionPolicyResolver();

    @Test
    void mapsTheAdministrationOwnedPolicySnapshot() {
        LoginInteractionVO value = resolver.resolve(snapshot("master", "pc", "password", null));

        assertEquals("pc", value.getAppType());
        assertEquals("password", value.getEnabledLoginMethods());
        assertEquals(Collections.singletonList("PASSWORD"), value.getAuthenticationMethods());
        assertEquals(LoginInteractionVO.ACTION_AUTHENTICATE, value.getExpectedAction());
        assertNull(value.getVerificationRequired());
    }

    @Test
    void mapsEveryRuntimeEnabledLoginMethodOntoAnAuthenticationMethod() {
        LoginInteractionVO value = resolver.resolve(snapshot("app-a", "wap", "password,social", totpMfaPolicy()));

        assertEquals("password,social", value.getEnabledLoginMethods());
        assertEquals(Arrays.asList("PASSWORD", "SOCIAL"), value.getAuthenticationMethods());
        assertEquals(LoginInteractionVO.ACTION_AUTHENTICATE, value.getExpectedAction());
    }

    @Test
    void keepsPasskeyLoginMethodButSkipsAccountFlowOnlyMethods() {
        LoginInteractionVO value = resolver.resolve(snapshot("app-b", "pc", "phone,passkey,password,email", null));

        assertEquals(Arrays.asList("PASSKEY", "PASSWORD"), value.getAuthenticationMethods());
    }

    @Test
    void interactionViewExposesNoLegacyMfaDisplayFields() {
        LoginInteractionVO value = resolver.resolve(snapshot("app-a", "pc", "password", totpMfaPolicy()));

        assertFalse(Arrays.stream(LoginInteractionVO.class.getDeclaredFields())
                .anyMatch(field -> field.getName().toLowerCase().startsWith("mfa")));
        assertEquals("app-a", value.getAppId());
    }

    @Test
    void interactionPayloadHasNoProtocolSecrets() {
        LoginInteractionVO value = resolver.resolve(snapshot("app-a", "pc", "password", null));

        assertFalse(Arrays.stream(LoginInteractionVO.class.getDeclaredFields())
                .anyMatch(field -> "clientSecret".equals(field.getName()) || "redirectUri".equals(field.getName())));
        assertEquals("app-a", value.getAppId());
    }

    private LoginPolicySnapshot snapshot(String appId, String appType, String methods,
                                         ApplicationMfaPolicySnapshot mfaPolicy) {
        return new LoginPolicySnapshot(ApplicationId.of(appId), TenantId.of("tenant-a"), appId + " name", appType,
                "https://cdn.example/" + appId + ".png", methods, mfaPolicy);
    }

    private ApplicationMfaPolicySnapshot totpMfaPolicy() {
        return new ApplicationMfaPolicySnapshot(MfaTriggerModeEnum.ALWAYS.getCode(), java.util.Collections.emptyList(),
                Collections.singletonList(MfaTypeEnum.TOTP.getCode()), null, false, null, true);
    }
}
