package com.github.sparkzxl.oauth.architecture;

import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AdministrationApiOperationModelCohesionTest {
    @Test
    void operationsReferenceOnlyTheirResourceSharedModelsAndStableRefs() throws Exception {
        for (Map.Entry<Path, String> entry : AdministrationApiSourceSupport.sources(AdministrationApiSourceSupport.API).entrySet()) {
            if (!entry.getKey().getFileName().toString().endsWith("Operations.java")) { continue; }
            String source = entry.getValue();
            String resource = AdministrationApiSourceSupport.resource(AdministrationApiSourceSupport.packageName(source));
            for (String dependency : AdministrationApiSourceSupport.imports(source)) {
                if (dependency.startsWith(AdministrationApiSourceSupport.ROOT)) {
                    assertTrue(resource.equals(AdministrationApiSourceSupport.resource(dependency))
                            || dependency.contains(".shared.") || dependency.endsWith("Ref"),
                            entry.getKey() + " -> " + dependency);
                }
            }
            assertFalse(java.util.regex.Pattern.compile("\\b(Long|Boolean|long|boolean)\\s+\\w+\\s*\\(")
                    .matcher(source).find(), "ambiguous primitive return: " + entry.getKey());
        }
    }
}
