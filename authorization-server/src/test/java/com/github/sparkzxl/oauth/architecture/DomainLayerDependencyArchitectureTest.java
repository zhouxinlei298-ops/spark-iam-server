package com.github.sparkzxl.oauth.architecture;

import java.io.IOException;
import org.junit.jupiter.api.Test;

class DomainLayerDependencyArchitectureTest {
    /** 2026-11-01 measured debt: 2026-10-31 baseline 579, minus 3 entries removed with the tenant auth-page asset CRUD stack, minus 2 paid by the password block list in-memory check (051 R7), plus 1 registered auth-page appearance cache key edge (e2cddcc); 0013 M1 knowledge verifier adapter edge is not counted (infrastructure→application is the sanctioned direction, no debt entry); each named consumer/target has a reason and removal condition in TSV. */
    private static final int CALIBRATED_DEPENDENCY_EDGES = 576;
    @Test
    void existingDebtMustBeExplicitAndCannotGrow() throws IOException {
        ConsolidationArchitectureSupport.assertDebt("layer", CALIBRATED_DEPENDENCY_EDGES);
    }
}
