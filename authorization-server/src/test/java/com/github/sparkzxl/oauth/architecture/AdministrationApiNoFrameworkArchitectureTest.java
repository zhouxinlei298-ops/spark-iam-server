package com.github.sparkzxl.oauth.architecture;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdministrationApiNoFrameworkArchitectureTest {
    @Test
    void apiUsesOnlyWireModelsAndStableValues() throws Exception {
        for (Map.Entry<Path, String> entry : AdministrationApiSourceSupport.sources(AdministrationApiSourceSupport.API).entrySet()) {
            for (String dependency : AdministrationApiSourceSupport.imports(entry.getValue())) {
                assertFalse(dependency.endsWith(".*"), "explicit imports required: " + dependency);
                assertTrue(dependency.startsWith("java.") || dependency.startsWith("lombok.")
                                || dependency.startsWith("com.fasterxml.jackson.")
                                || dependency.startsWith(AdministrationApiSourceSupport.ROOT),
                        entry.getKey() + " has non-neutral dependency " + dependency);
            }
        }
    }

    @Test
    void publishedPomDoesNotLeakServerOnlyRuntimeDependencies() throws Exception {
        Path[] poms = {
                Paths.get("../integrations/administration-api/pom.xml"),
                Paths.get("../integrations/pom.xml")
        };
        for (Path pomPath : poms) {
            String pom = new String(Files.readAllBytes(pomPath), StandardCharsets.UTF_8);
            Matcher dependencies = Pattern.compile("(?s)<dependency>(.*?)</dependency>").matcher(pom);
            while (dependencies.find()) {
                String dependency = dependencies.group(1);
                assertFalse(dependency.contains("<artifactId>shared-kernel</artifactId>"), pomPath + ": " + dependency);
                if (dependency.contains("<groupId>org.mapstruct</groupId>")
                        || dependency.contains("spring-boot-configuration-processor")) {
                    assertTrue(dependency.contains("<scope>provided</scope>")
                            && dependency.contains("<optional>true</optional>"), pomPath + ": " + dependency);
                }
            }
        }
    }
}
