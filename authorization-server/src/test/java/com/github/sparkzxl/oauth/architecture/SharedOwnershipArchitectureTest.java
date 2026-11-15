package com.github.sparkzxl.oauth.architecture;

import java.io.IOException;
import org.junit.jupiter.api.Test;

class SharedOwnershipArchitectureTest {
    /** 2026-10-18 measured debt; each named consumer/target has a reason and removal condition in TSV. */
    private static final int CALIBRATED_DEPENDENCY_EDGES = 1;
    @Test
    void existingDebtMustBeExplicitAndCannotGrow() throws IOException {
        ConsolidationArchitectureSupport.assertDebt("shared", CALIBRATED_DEPENDENCY_EDGES);
    }
}
