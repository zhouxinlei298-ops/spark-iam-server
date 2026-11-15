package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import java.util.LinkedHashMap;
import java.util.Map;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.AuthenticatedIdentitySnapshot;
import com.github.sparkzxl.oauth.sharedkernel.identity.SubjectId;
import com.github.sparkzxl.oauth.sharedkernel.identity.TenantId;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Authenticated身份快照Mapper测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class AuthenticatedIdentitySnapshotMapperTest {

    private final AuthenticatedIdentitySnapshotMapper mapper = new AuthenticatedIdentitySnapshotMapper();

    @Test
    void parsesJsonObjectAttributeIntoStructuredValue() {
        Map<String, String> attributes = new LinkedHashMap<>();
        attributes.put("metadata", "{\"level\":5,\"role\":\"admin\"}");

        Map<String, Object> principalAttributes = mapper.map(snapshot(attributes)).principal().attributes();

        Object value = principalAttributes.get("metadata");
        assertInstanceOf(JSONObject.class, value, "JSON object string should be parsed into JSONObject");
        assertEquals(5, ((JSONObject) value).get("level"));
        assertEquals("admin", ((JSONObject) value).get("role"));
    }

    @Test
    void parsesJsonArrayAttributeIntoStructuredValue() {
        Map<String, String> attributes = new LinkedHashMap<>();
        attributes.put("tags", "[\"alpha\",\"beta\"]");

        Map<String, Object> principalAttributes = mapper.map(snapshot(attributes)).principal().attributes();

        Object value = principalAttributes.get("tags");
        assertInstanceOf(JSONArray.class, value, "JSON array string should be parsed into JSONArray");
        assertEquals(2, ((JSONArray) value).size());
        assertEquals("alpha", ((JSONArray) value).get(0));
    }

    @Test
    void keepsPlainTextAttributeAsString() {
        Map<String, String> attributes = new LinkedHashMap<>();
        attributes.put("department", "engineering");
        attributes.put("code", "42");

        Map<String, Object> principalAttributes = mapper.map(snapshot(attributes)).principal().attributes();

        assertEquals("engineering", principalAttributes.get("department"));
        assertEquals("42", principalAttributes.get("code"));
    }

    @Test
    void exposesTenantIdAsAnIdentityClaim() {
        assertEquals("tenant-a", mapper.map(snapshot(new LinkedHashMap<>())).claims().get("tenant_id"));
    }

    @Test
    void exposesUserTypeAttributesForProtocolClaimMapping() {
        Map<String, String> attributes = new LinkedHashMap<>();
        attributes.put("user_type", "master");
        attributes.put("user_type_name", "管理端用户");

        AuthenticatedIdentity identity = mapper.map(snapshot(attributes));

        assertEquals("master", identity.principal().attributes().get("userType"));
        assertEquals("管理端用户", identity.principal().attributes().get("userTypeName"));
    }

    @Test
    void exposesProtectedContactProjectionsAsOidcClaims() {
        AuthenticatedIdentity identity = mapper.map(snapshot(new LinkedHashMap<>()));

        assertEquals("a****e@example.com", identity.principal().email());
        assertEquals("a****e@example.com", identity.claims().get("email"));
        assertEquals("138****8000", identity.claims().get("phone_number"));
    }

    @Test
    void keepsLoginNameFullNameAndNicknameInDistinctFields() {
        AuthenticatedIdentitySnapshot snapshot = new AuthenticatedIdentitySnapshot(
                SubjectId.of("1"), TenantId.of("tenant-a"), "alice", "Alice Zhang", "Ali",
                "a****e@example.com", null, "Ali", null, null, null, null,
                Boolean.TRUE, Boolean.FALSE, new LinkedHashMap<>(), null);

        AuthenticatedIdentity identity = mapper.map(snapshot);

        assertEquals("alice", identity.principal().username());
        assertEquals("Ali", identity.principal().displayName());
        assertEquals("alice", identity.claims().get("preferred_username"));
        assertEquals("Alice Zhang", identity.claims().get("name"));
        assertEquals("Ali", identity.claims().get("nickname"));
    }

    @Test
    void leavesMalformedJsonAsString() {
        Map<String, String> attributes = new LinkedHashMap<>();
        attributes.put("broken", "{not valid json");

        Map<String, Object> principalAttributes = mapper.map(snapshot(attributes)).principal().attributes();

        assertEquals("{not valid json", principalAttributes.get("broken"));
    }

    @Test
    void legacySnapshotDoesNotAcquireGenerationFromCustomAttributes() {
        Map<String, String> attributes = new LinkedHashMap<>();
        attributes.put("credential_generation", "999");
        assertNull(mapper.map(snapshot(attributes)).credentialGeneration());
    }

    @Test
    void materializedGenerationIsStrictlyConsumedByOnlineValidator() {
        com.github.sparkzxl.iam.core.user.OnlineCredentialGenerationValidator validator =
                new com.github.sparkzxl.iam.core.user.OnlineCredentialGenerationValidator(
                        (tenantId, subjectId) -> 52L);

        AuthenticatedIdentity current = mapper.map(snapshot(new LinkedHashMap<>(), 52L));

        assertEquals(Long.valueOf(52L), current.credentialGeneration());
        assertTrue(validator.isCurrent(current));
        assertFalse(validator.isCurrent(mapper.map(snapshot(new LinkedHashMap<>(), 51L))));
        assertFalse(validator.isCurrent(mapper.map(snapshot(new LinkedHashMap<>(), 53L))));
        assertFalse(validator.isCurrent(mapper.map(snapshot(new LinkedHashMap<>(), null))));
    }

    private static AuthenticatedIdentitySnapshot snapshot(Map<String, String> attributes) {
        return snapshot(attributes, null);
    }

    private static AuthenticatedIdentitySnapshot snapshot(Map<String, String> attributes,
                                                          Long credentialGeneration) {
        return new AuthenticatedIdentitySnapshot(
                SubjectId.of("1"), TenantId.of("tenant-a"), "alice", "Alice", "Alice",
                "a****e@example.com", "138****8000", null, null, null, null, null,
                Boolean.TRUE, Boolean.FALSE, attributes, credentialGeneration);
    }
}
