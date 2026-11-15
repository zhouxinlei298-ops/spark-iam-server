package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.server.user.UserIdentityNotFoundException;
import java.util.Collections;
import java.util.LinkedHashMap;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.AuthenticatedIdentitySnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.IdentitySnapshotNotFoundException;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.UserIdentityQuery;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.ApolloUserDetailsService;
import com.github.sparkzxl.oauth.sharedkernel.identity.SubjectId;
import com.github.sparkzxl.oauth.sharedkernel.identity.TenantId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Apollo用户详情服务测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@ExtendWith(MockitoExtension.class)
class ApolloUserDetailsServiceTest {

    @Mock
    private UserIdentityQuery userIdentityQuery;

    private ApolloUserDetailsService service;

    @BeforeEach
    void setUp() {
        service = new ApolloUserDetailsService(userIdentityQuery);
    }

    @Test
    void loadsAnActiveUserWithoutExposingThePassword() {
        when(userIdentityQuery.findBySubjectId(SubjectId.of("42"))).thenReturn(snapshot());

        AuthenticatedIdentity result = service.loadBySubject("42");

        assertEquals("42", result.principal().subject());
        assertEquals("alice", result.principal().username());
        assertEquals("alice-z", result.principal().displayName());
        assertEquals("tenant-a", result.principal().tenantId());
        assertEquals("Alice Zhang", result.claims().get("name"));
        assertEquals("https://cdn.example/avatar.png", result.claims().get("picture"));
        assertEquals("Hangzhou", result.claims().get("address"));
        assertFalse(result.principal().attributes().containsKey("password"));
        assertFalse(result.claims().containsKey("password"));
        verify(userIdentityQuery, times(1)).findBySubjectId(SubjectId.of("42"));
    }

    @Test
    void loadBySubjectPreservesTheOriginalIndependentGeneration() {
        when(userIdentityQuery.findBySubjectId(SubjectId.of("42"))).thenReturn(snapshot(52L));

        AuthenticatedIdentity result = service.loadBySubject("42");

        assertEquals(Long.valueOf(52L), result.credentialGeneration());
        verify(userIdentityQuery, times(1)).findBySubjectId(SubjectId.of("42"));
    }

    @Test
    void legacySnapshotStaysNullInsteadOfPromotingCustomAttributes() {
        LinkedHashMap<String, String> attributes = new LinkedHashMap<>();
        attributes.put("user_type", "employee");
        attributes.put("credential_generation", "999");
        when(userIdentityQuery.findBySubjectId(SubjectId.of("42")))
                .thenReturn(snapshot(null, attributes));

        AuthenticatedIdentity result = service.loadBySubject("42");

        assertNull(result.credentialGeneration());
        verify(userIdentityQuery, times(1)).findBySubjectId(SubjectId.of("42"));
    }

    @Test
    void distinguishesDisabledAndMissingUsersInternally() {
        when(userIdentityQuery.findBySubjectId(SubjectId.of("disabled"))).thenThrow(
                new IdentitySnapshotNotFoundException(IdentitySnapshotNotFoundException.Reason.USER_DISABLED));
        when(userIdentityQuery.findBySubjectId(SubjectId.of("missing"))).thenThrow(
                new IdentitySnapshotNotFoundException(IdentitySnapshotNotFoundException.Reason.USER_NOT_FOUND));

        assertEquals(UserIdentityNotFoundException.Reason.USER_DISABLED,
                assertThrows(UserIdentityNotFoundException.class, () -> service.loadBySubject("disabled")).reason());
        assertEquals(UserIdentityNotFoundException.Reason.USER_NOT_FOUND,
                assertThrows(UserIdentityNotFoundException.class, () -> service.loadBySubject("missing")).reason());
    }

    @Test
    void convertsAnAlreadyVerifiedSnapshotWithoutAnotherQuery() {
        AuthenticatedIdentity result = service.toAuthenticatedIdentity(snapshot());

        assertEquals("42", result.principal().subject());
        assertEquals("Alice Zhang", result.claims().get("name"));
        assertEquals("employee", result.claims().get("userType"));
        assertNull(result.claims().get("userTypeName"));
        verifyNoInteractions(userIdentityQuery);
    }

    private AuthenticatedIdentitySnapshot snapshot() {
        return snapshot(null, new LinkedHashMap<>(Collections.singletonMap("user_type", "employee")));
    }

    private AuthenticatedIdentitySnapshot snapshot(Long credentialGeneration) {
        return snapshot(credentialGeneration,
                new LinkedHashMap<>(Collections.singletonMap("user_type", "employee")));
    }

    private AuthenticatedIdentitySnapshot snapshot(Long credentialGeneration,
                                                   LinkedHashMap<String, String> attributes) {
        return new AuthenticatedIdentitySnapshot(SubjectId.of("42"), TenantId.of("tenant-a"), "alice", "Alice Zhang",
                "alice-z", "alice@example.com", null, "alice-z", "https://cdn.example/avatar.png", "female",
                "2000-01-01", "Hangzhou", null, null, attributes, credentialGeneration);
    }

}
