package com.github.sparkzxl.oauth.architecture;

import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AdministrationApiPackageShapeArchitectureTest {
    @Test
    void onlyDeclaredResourcePackagesExistAndFullResultsNeverCrossResourceBoundaries() throws Exception {
        for (Map.Entry<Path, String> entry : AdministrationApiSourceSupport.sources(AdministrationApiSourceSupport.API).entrySet()) {
            String name = AdministrationApiSourceSupport.packageName(entry.getValue());
            assertTrue(name.startsWith(AdministrationApiSourceSupport.ROOT), name);
            String tail = name.substring(AdministrationApiSourceSupport.ROOT.length());
            assertTrue(tail.matches("principal\\.(user|organization|enterprise|access|onboarding)(\\.(command|query|result|ref))?"
                    + "|platform\\.(area|dictionary|protection)(\\.(command|query|result|ref))?"
                    + "|shared\\.(error|paging|invocation|query)"), name);
            String resource = AdministrationApiSourceSupport.resource(name);
            for (String dependency : AdministrationApiSourceSupport.imports(entry.getValue())) {
                if (dependency.startsWith(AdministrationApiSourceSupport.ROOT)
                        && !dependency.contains(".shared.")) {
                    assertTrue(resource.equals(AdministrationApiSourceSupport.resource(dependency))
                            || dependency.endsWith("Ref"), entry.getKey() + " -> " + dependency);
                }
            }
        }
    }
}
