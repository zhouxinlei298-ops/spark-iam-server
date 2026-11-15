package com.github.sparkzxl.oauth.architecture;

import com.github.sparkzxl.iam.authentication.AuthenticationMethodRegistry;
import com.github.sparkzxl.iam.server.authentication.CredentialVerificationAuthenticator;
import com.github.sparkzxl.iam.server.authentication.CredentialVerificationRequest;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssUploadRecordVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.FileChunkService;
import com.github.sparkzxl.oauth.administration.platform.interfaces.FileChunkController;
import com.github.sparkzxl.oauth.administration.shared.contract.application.LoginPolicySnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.application.RegisteredClientSnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.application.RegisteredClientSnapshotQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.AuthenticatedIdentitySnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.UserIdentityQuery;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.ApolloUserDetailsService;
import com.github.sparkzxl.oauth.iam.authorization.application.service.ApolloSocialInteractionService;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.AuthorizationSocialProviderFacade;
import com.github.sparkzxl.oauth.iam.authorization.application.service.AuthorizationInteractionServiceImpl;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository.ApolloRegisteredClientRepository;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository.RegisteredClientSnapshotQueryPort;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * StageOneContractBoundary测试。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
class StageOneContractBoundaryTest {

    @Test
    void snapshotsAreImmutableAndDoNotContainCredentialFields() {
        assertTrue(Modifier.isFinal(AuthenticatedIdentitySnapshot.class.getModifiers()));
        assertTrue(Modifier.isFinal(RegisteredClientSnapshot.class.getModifiers()));
        assertTrue(Modifier.isFinal(LoginPolicySnapshot.class.getModifiers()));
        assertFalse(hasFieldNamed(AuthenticatedIdentitySnapshot.class, "password"));
        assertFalse(hasFieldNamed(RegisteredClientSnapshot.class, "secret"));
    }

    @Test
    void authorizationSideEntryPointsDependOnlyOnAdministrationContracts() {
        assertTrue(hasConstructorParameter(AuthorizationInteractionServiceImpl.class,
                AuthenticationMethodRegistry.class));
        assertEquals(UserIdentityQuery.class,
                onlyConstructor(ApolloUserDetailsService.class).getParameterTypes()[0]);
        assertTrue(hasConstructorParameter(ApolloRegisteredClientRepository.class,
                RegisteredClientSnapshotQueryPort.class));
        assertTrue(hasConstructorParameter(AuthorizationInteractionServiceImpl.class,
                com.github.sparkzxl.oauth.administration.shared.contract.application.TenantLoginPolicyQuery.class));
        assertTrue(hasConstructorParameter(AuthorizationInteractionServiceImpl.class,
                RegisteredClientSnapshotQuery.class));
        assertTrue(hasConstructorParameter(ApolloSocialInteractionService.class, com.github.sparkzxl.oauth.administration.shared.contract.application.TenantLoginPolicyQuery.class));
        assertTrue(hasConstructorParameter(ApolloSocialInteractionService.class, AuthorizationSocialProviderFacade.class));
    }

    @Test
    void credentialVerificationReturnsTheTrustedIdentitySnapshot() throws NoSuchMethodException {
        assertEquals(com.github.sparkzxl.iam.server.authentication.CredentialVerificationResult.class,
                CredentialVerificationAuthenticator.class
                        .getMethod("authenticate", CredentialVerificationRequest.class)
                        .getReturnType());
    }

    @Test
    void migratedControllersExposeApplicationContractsAndViewModels() throws NoSuchMethodException {
        assertEquals(FileChunkService.class, onlyConstructor(FileChunkController.class).getParameterTypes()[0]);
        assertEquals("java.util.List<" + OssUploadRecordVO.class.getName() + ">",
                FileChunkService.class.getMethod("getFileList").getGenericReturnType().getTypeName());
        assertEquals("com.github.sparkzxl.core.base.result.R<java.util.List<"
                        + OssUploadRecordVO.class.getName() + ">>",
                FileChunkController.class.getMethod("getFileList").getGenericReturnType().getTypeName());
    }

    private boolean hasFieldNamed(Class<?> type, String name) {
        for (Field field : type.getDeclaredFields()) {
            if (field.getName().toLowerCase().contains(name)) {
                return true;
            }
        }
        return false;
    }

    private Constructor<?> onlyConstructor(Class<?> type) {
        Constructor<?>[] constructors = type.getDeclaredConstructors();
        assertEquals(1, constructors.length);
        assertEquals(1, constructors[0].getParameterTypes().length);
        return constructors[0];
    }

    private boolean hasConstructorParameter(Class<?> type, Class<?> expectedType) {
        for (Constructor<?> constructor : type.getDeclaredConstructors()) {
            for (Class<?> parameterType : constructor.getParameterTypes()) {
                if (expectedType.equals(parameterType)) {
                    return true;
                }
            }
        }
        return false;
    }
}
