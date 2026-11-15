package com.github.sparkzxl.oauth.administration.principal.interfaces.http;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Phase 7A: user confirmed no external consumers on 2026-10-18; five legacy SDK slices are removed locally. */
class AdministrationApiRemovedContractGuardTest {
    private static final Set<String> REMOVED_METHODS = new HashSet<>(Arrays.asList(
            "organizationUserList", "stationUserList", "getUserByPhoneNumberAndOrganizationId", "updateUserCustomData", "registerUser"));
    private static final List<String> REMOVED_PATHS = Arrays.asList(
            "/organizations:users", "/stations:users", "/users:by-phone-and-organization", "/users/{id}:custom-data", "/users:register");

    @Test
    void sdkAndApplicationServicesCannotRestoreRemovedMethods() throws Exception {
        for (Class<?> type : new Class<?>[]{
                com.github.sparkzxl.integration.admin.api.principal.user.UserAdministrationOperations.class,
                com.github.sparkzxl.integration.admin.api.principal.organization.OrganizationAdministrationOperations.class,
                com.github.sparkzxl.integration.admin.api.principal.organization.StationAdministrationOperations.class,
                com.github.sparkzxl.oauth.administration.principal.application.service.UserService.class,
                com.github.sparkzxl.oauth.administration.principal.application.service.OrganizationService.class,
                com.github.sparkzxl.oauth.administration.principal.application.service.StationService.class}) {
            for (Method method : type.getMethods()) {
                assertFalse(REMOVED_METHODS.contains(method.getName()), type.getName() + "#" + method.getName());
                assertFalse(Arrays.asList("getByPhoneNumberAndOrganizationId", "updateCustomData").contains(method.getName()), method.toString());
            }
        }
        assertThrows(ClassNotFoundException.class, () -> Class.forName("com.github.sparkzxl.oauth.administration.api.identity.UserRegistrationCommand"));
    }

    @Test
    void serverAndClientSourcesCannotRestoreRemovedPaths() throws Exception {
        for (Path root : Arrays.asList(Paths.get("src/main/java/com/github/sparkzxl/oauth/administration/principal/interfaces"),
                Paths.get("../integrations/administration-client-http/src/main/java"))) {
            try (Stream<Path> files = Files.walk(root)) {
                for (Iterator<Path> iterator = files.filter(p -> p.toString().endsWith(".java")).iterator(); iterator.hasNext();) {
                    Path file = iterator.next();
                    String source = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
                    for (String path : REMOVED_PATHS) { assertFalse(source.contains('"' + path + '"'), file + ": " + path); }
                }
            }
        }
    }
}
