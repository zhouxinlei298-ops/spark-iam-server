package org.apollo.oauth.architecture;

import java.io.IOException;
import org.junit.jupiter.api.Test;

class CrossDomainPersistenceArchitectureTest {
    /** 2026-10-18 measured debt; each named consumer/target has a reason and removal condition in TSV. */
    private static final int CALIBRATED_DEPENDENCY_EDGES = 90;
    @Test
    void existingDebtMustBeExplicitAndCannotGrow() throws IOException {
        ConsolidationArchitectureSupport.assertDebt("persistence", CALIBRATED_DEPENDENCY_EDGES);
    }
}
