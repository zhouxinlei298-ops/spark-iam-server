package com.github.sparkzxl.oauth.administration.principal.interfaces.http;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** SDK 包迁移的源码与协议中立性回归守卫。 */
class AdministrationApiPackageMigrationTest {
    private static final Path SOURCE = Paths.get("../integrations/administration-api/src/main/java");

    @Test
    void publishedSourcesUseOnlyNewPackageRoot() throws Exception {
        List<Path> files;
        try (Stream<Path> walk = Files.walk(SOURCE)) {
            files = walk.filter(path -> path.toString().endsWith(".java")).collect(Collectors.toList());
        }
        assertFalse(files.isEmpty(), "SDK source scan must not silently pass an empty tree");
        for (Path file : files) {
            String source = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
            assertTrue(source.startsWith("package com.github.sparkzxl.integration.admin.api."), file.toString());
            assertFalse(source.contains("com.github.sparkzxl.oauth.administration.api"), file.toString());
            for (String dependency : new String[]{"org.springframework.", "org.apache.dubbo.",
                    "javax.servlet.", "jakarta.servlet.", "com.baomidou.", "com.alibaba.fastjson."}) {
                assertFalse(source.contains("import " + dependency), file + ": " + dependency);
            }
        }
    }

    @Test
    void oldAndRemovedContractTypesAreNotOnRuntimeClasspath() {
        for (String type : new String[]{"com.github.sparkzxl.oauth.administration.api.identity.UserAdministrationOperations",
                "com.github.sparkzxl.integration.admin.api.principal.user.command.UserRegistrationCommand"}) {
            assertThrows(ClassNotFoundException.class, () -> Class.forName(type), type);
        }
    }
}
