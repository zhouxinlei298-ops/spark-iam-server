package org.apollo.oauth.architecture;

import java.io.IOException;
import org.junit.jupiter.api.Test;

class DomainLayerDependencyArchitectureTest {
    /** 2026-10-26 measured debt (2026-10-23 calibration minus 17 edges removed with the retired enterprise auth/qualification/subject surface); each named consumer/target has a reason and removal condition in TSV. */
    private static final int CALIBRATED_DEPENDENCY_EDGES = 577;
    @Test
    void existingDebtMustBeExplicitAndCannotGrow() throws IOException {
        ConsolidationArchitectureSupport.assertDebt("layer", CALIBRATED_DEPENDENCY_EDGES);
    }
}
