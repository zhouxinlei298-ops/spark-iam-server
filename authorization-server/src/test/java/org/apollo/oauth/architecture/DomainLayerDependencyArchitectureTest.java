package org.apollo.oauth.architecture;

import java.io.IOException;
import org.junit.jupiter.api.Test;

class DomainLayerDependencyArchitectureTest {
    /** 2026-10-31 measured debt (2026-10-26 calibration plus 2 edges for the 051 work-order execution preparation snapshot); each named consumer/target has a reason and removal condition in TSV. */
    private static final int CALIBRATED_DEPENDENCY_EDGES = 579;
    @Test
    void existingDebtMustBeExplicitAndCannotGrow() throws IOException {
        ConsolidationArchitectureSupport.assertDebt("layer", CALIBRATED_DEPENDENCY_EDGES);
    }
}
