package org.apollo.oauth.architecture;

import java.io.IOException;
import org.junit.jupiter.api.Test;

class DomainLayerDependencyArchitectureTest {
    /** 2026-10-23 measured debt (2026-10-18 baseline + RBAC page query / port relocation / SMS context edges); each named consumer/target has a reason and removal condition in TSV. */
    private static final int CALIBRATED_DEPENDENCY_EDGES = 588;
    @Test
    void existingDebtMustBeExplicitAndCannotGrow() throws IOException {
        ConsolidationArchitectureSupport.assertDebt("layer", CALIBRATED_DEPENDENCY_EDGES);
    }
}
