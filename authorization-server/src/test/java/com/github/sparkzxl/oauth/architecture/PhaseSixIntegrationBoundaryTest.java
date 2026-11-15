package com.github.sparkzxl.oauth.architecture;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Locale;
import com.github.sparkzxl.oauth.administration.oauth.application.service.ApplicationClientAdmissionValidator;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApolloClientSpecification;
import com.github.sparkzxl.oauth.iam.authorization.interfaces.AuthorizationInteractionController;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.ApolloProtocolPolicyService;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository.ApolloRegisteredClientRepository;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository.ApolloTokenPolicyAdapter;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository.ClientTenantAdapter;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository.RegisteredClientSnapshotAssembler;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository.RegisteredClientSnapshotQueryAdapter;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository.RegisteredClientSnapshotQueryPort;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 阶段SixIntegrationBoundary测试。
 *
 * @author zhouxinlei
 * @since 2026-09-05
 */
class PhaseSixIntegrationBoundaryTest {

    @Test
    void registeredClientRepositoryIsOnlyASparkIamCompatibilityEntryPoint() throws IOException {
        Class<?>[] dependencies = {
                RegisteredClientSnapshotQueryPort.class,
                RegisteredClientSnapshotAssembler.class,
                ApolloProtocolPolicyService.class
        };
        assertArrayEquals(dependencies, onlyConstructor(ApolloRegisteredClientRepository.class).getParameterTypes());

        String source = source(ApolloRegisteredClientRepository.class);
        assertFalse(containsIgnoreCase(source, "select ", "insert ", "update ", "delete from "));
        assertFalse(source.contains("ApplicationTokenPolicyResolver"));
        assertFalse(source.contains("ResponseEntity"));
        assertFalse(source.contains("code/message/result"));
    }

    @Test
    void snapshotAssemblySeparatesAdmissionPolicyTokenOverrideAndTenantId() {
        Class<?>[] dependencies = {
                ApolloClientSpecification.class,
                ApolloTokenPolicyAdapter.class,
                ClientTenantAdapter.class
        };
        assertArrayEquals(dependencies, onlyConstructor(RegisteredClientSnapshotAssembler.class).getParameterTypes());
        assertTrue(hasConstructorDependency(ApplicationClientAdmissionValidator.class, ApolloClientSpecification.class));
    }

    @Test
    void iamConsumesOnlyTheStableAdministrationSnapshotQueryContract() {
        Class<?>[] dependencies = {
                com.github.sparkzxl.oauth.administration.shared.contract.application.RegisteredClientSnapshotQuery.class
        };
        assertArrayEquals(dependencies, onlyConstructor(RegisteredClientSnapshotQueryAdapter.class).getParameterTypes());
    }

    @Test
    void interactionControllerStaysAnHttpResponseAdapter() throws IOException {
        String source = source(AuthorizationInteractionController.class);
        assertFalse(source.contains("IamResponse"));
        assertFalse(source.contains("IamResponses"));
        assertTrue(Files.readAllLines(sourcePath(AuthorizationInteractionController.class),
                StandardCharsets.UTF_8).size() < 300);
    }

    private Constructor<?> onlyConstructor(Class<?> type) {
        Constructor<?>[] constructors = type.getDeclaredConstructors();
        assertEquals(1, constructors.length);
        return constructors[0];
    }

    private boolean hasConstructorDependency(Class<?> type, Class<?> dependency) {
        for (Constructor<?> constructor : type.getDeclaredConstructors()) {
            if (Arrays.asList(constructor.getParameterTypes()).contains(dependency)) {
                return true;
            }
        }
        return false;
    }

    private boolean containsIgnoreCase(String source, String... values) {
        String lowerCase = source.toLowerCase(Locale.ROOT);
        for (String value : values) {
            if (lowerCase.contains(value)) {
                return true;
            }
        }
        return false;
    }

    private String source(Class<?> type) throws IOException {
        return new String(Files.readAllBytes(sourcePath(type)), StandardCharsets.UTF_8);
    }

    private Path sourcePath(Class<?> type) {
        try {
            Path testClasses = Paths.get(type.getProtectionDomain().getCodeSource().getLocation().toURI())
                    .toAbsolutePath().normalize();
            Path sourceRoot = testClasses.getParent().getParent().resolve("src/main/java");
            return sourceRoot.resolve(type.getName().replace('.', '/') + ".java");
        } catch (URISyntaxException exception) {
            throw new IllegalStateException("Cannot locate source for " + type.getName(), exception);
        }
    }
}
