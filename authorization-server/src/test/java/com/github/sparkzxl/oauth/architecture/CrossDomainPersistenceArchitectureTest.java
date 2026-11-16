package com.github.sparkzxl.oauth.architecture;

import java.io.IOException;
import org.junit.jupiter.api.Test;

class CrossDomainPersistenceArchitectureTest {
    /** 2026-11-07 measured debt (2026-10-26 calibration minus the application sequence edge removed by request-key derivation); each named consumer/target has a reason and removal condition in TSV. */
    private static final int CALIBRATED_DEPENDENCY_EDGES = 88;
    @Test
    void existingDebtMustBeExplicitAndCannotGrow() throws IOException {
        ConsolidationArchitectureSupport.assertDebt("persistence", CALIBRATED_DEPENDENCY_EDGES);
    }
}
