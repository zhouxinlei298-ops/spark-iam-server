package com.github.sparkzxl.oauth.architecture;

import java.io.IOException;
import org.junit.jupiter.api.Test;

class ControllerRouteBaselineArchitectureTest {
    @Test
    void controllerAndMethodMappingAnnotationsRemainUnchanged() throws IOException {
        ConsolidationArchitectureSupport.assertFrozen("routes.tsv",
                ConsolidationArchitectureSupport.annotations("@(?:\\w*Mapping)\\s*\\([^)]*\\)"));
    }
}
