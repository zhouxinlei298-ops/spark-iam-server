package com.github.sparkzxl.oauth.architecture;

import java.io.IOException;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DomainPackageShapeArchitectureTest {
    @Test
    void domainRootsAndLayersStayFlat() throws IOException {
        Set<String> layers = new HashSet<>(Arrays.asList("interfaces", "application", "domain", "infrastructure"));
        for (String name : ConsolidationArchitectureSupport.sources().keySet()) {
            String[] parts = ConsolidationArchitectureSupport.boundary(name);
            if (parts == null) {
                assertFalse(name.startsWith("com.github.sparkzxl.oauth.administration.") || name.startsWith("com.github.sparkzxl.oauth.iam."),
                        "Class must reside below a domain and layer: " + name);
                continue;
            }
            Set<String> domains = new HashSet<>("administration".equals(parts[0])
                    ? Arrays.asList("principal", "oauth", "authentication", "platform", "shared")
                    : Arrays.asList("authorization", "telemetry", "shared"));
            assertTrue(domains.contains(parts[1]), name);
            if ("shared".equals(parts[1])) {
                assertTrue(layers.contains(parts[2]) || ("administration".equals(parts[0]) && "contract".equals(parts[2]))
                        || ("iam".equals(parts[0]) && "context".equals(parts[2])), name);
            } else { assertTrue(layers.contains(parts[2]), name); }
            String[] segments = name.split("\\.");
            // 0016 改名后包根 com.github.sparkzxl 多一层，内容段起始索引 6 → 7。
            for (int i = 7; i < segments.length - 1; i++) {
                // Phase 5.3 stable identity contract group is not a nested business implementation.
                if (i == 7 && "shared".equals(parts[1]) && "contract".equals(parts[2]) && "identity".equals(segments[i])) { continue; }
                assertFalse(domains.contains(segments[i]) || Arrays.asList("identity", "organization", "access", "enterprise").contains(segments[i]), "Nested business domain: " + name);
            }
        }
    }
}
