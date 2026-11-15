package com.github.sparkzxl.oauth.architecture;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 发布契约必须显式声明传输边界；不能只新增 API 接口而遗漏客户端或 Provider。
 */
class AdministrationApiTransportCoverageArchitectureTest {
    private static final Set<String> DUBBO_ONLY = new HashSet<>(Arrays.asList(
            "ProtectedFieldRevealAdministrationOperations",
            "ProtectedFieldRevealAuditAdministrationOperations",
            "UserPlaintextDataAdministrationOperations"));

    @Test
    void everyPublishedContractHasAnExplicitTransportAndProvider() throws Exception {
        Path api = AdministrationApiSourceSupport.API;
        Path http = Paths.get("../integrations/administration-client-http/src/main/java/com/github/sparkzxl/integration/admin/http");
        Path dubbo = Paths.get("../integrations/administration-client-dubbo/src/main/java/com/github/sparkzxl/integration/admin/dubbo");
        Path providers = Paths.get("src/main/java/com/github/sparkzxl/oauth/administration");
        Set<String> providerNames;
        try (Stream<Path> files = Files.walk(providers)) {
            providerNames = files.map(path -> path.getFileName().toString())
                    .filter(name -> name.endsWith("OperationsDubboImpl.java"))
                    .collect(Collectors.toSet());
        }
        try (Stream<Path> files = Files.walk(api)) {
            for (Path contract : files.filter(path -> path.getFileName().toString().endsWith("Operations.java"))
                    .collect(Collectors.toList())) {
                String name = contract.getFileName().toString().replace(".java", "");
                assertTrue(Files.exists(dubbo.resolve("Dubbo" + name + ".java")),
                        "missing Dubbo client for " + name);
                if (!DUBBO_ONLY.contains(name)) {
                    assertTrue(Files.exists(http.resolve("Http" + name + ".java")),
                            "missing HTTP client for " + name);
                }
                assertTrue(providerNames.contains(name + "DubboImpl.java"), "missing Dubbo provider for " + name);
            }
        }
        assertFalse(providerNames.isEmpty());
    }
}
