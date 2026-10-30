package org.apollo.oauth.architecture;

import java.io.IOException;
import org.junit.jupiter.api.Test;

class CrossDomainPersistenceArchitectureTest {
    /** 2026-10-26 measured debt (2026-10-23 calibration minus 2 edges removed with the retired enterprise auth/subject reveal lookups); each named consumer/target has a reason and removal condition in TSV. */
    private static final int CALIBRATED_DEPENDENCY_EDGES = 88;
    @Test
    void existingDebtMustBeExplicitAndCannotGrow() throws IOException {
        ConsolidationArchitectureSupport.assertDebt("persistence", CALIBRATED_DEPENDENCY_EDGES);
    }
}
