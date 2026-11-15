package com.github.sparkzxl.oauth.architecture;

import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AdministrationApiNamingArchitectureTest {
    @Test
    void contractsHaveExplicitIntentNames() throws Exception {
        for (Map.Entry<Path, String> entry : AdministrationApiSourceSupport.sources(AdministrationApiSourceSupport.API).entrySet()) {
            String name = entry.getKey().getFileName().toString().replace(".java", "");
            String source = entry.getValue();
            assertFalse(name.endsWith("DTO") || name.endsWith("Request") || name.endsWith("Response"), name);
            if (!AdministrationApiSourceSupport.packageName(source).contains(".shared.")) {
                assertTrue(name.matches(".*(Command|Query|Result|Ref|Operations)") || source.contains("enum " + name), name);
            }
            for (String bad : Arrays.asList("forgot密码", "手机号编号", "社交Credit", "And资质")) {
                assertFalse(source.contains(bad), entry.getKey() + ": " + bad);
            }
        }
    }
}
