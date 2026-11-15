package com.github.sparkzxl.oauth.architecture;

import java.io.IOException;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertFalse;

class RuntimeAdministrationSnapshotArchitectureTest {
    /** 2026-10-31: legacy edges plus 2026-10-19..23 SMS OTP edges plus 8 edges for the 051 step-up (incl. signing-key controller guard port) plus the 051 review fix EXECUTED-audit ticket edge on IamSignKeyController; named with removal conditions in runtime.tsv. */
    private static final int LEGACY_NON_CONTRACT_EDGES = 32;

    @Test
    void noNewRuntimeDependencyOutsideStableContracts() throws IOException {
        ConsolidationArchitectureSupport.assertDebt("runtime", LEGACY_NON_CONTRACT_EDGES);
    }

    @Test
    void iamCannotReferenceAdministrationPersistence() throws IOException {
        for (Map.Entry<String, String> entry : ConsolidationArchitectureSupport.sources().entrySet()) {
            if (!entry.getKey().startsWith("com.github.sparkzxl.oauth.iam.")) { continue; }
            assertFalse(java.util.regex.Pattern.compile("\\bcom\\.github\\.sparkzxl\\.oauth\\.administration\\.[A-Za-z0-9_.]+\\.(infrastructure\\.(entity|mapper|repository)|domain\\.repository)\\.[A-Za-z0-9_*]+")
                    .matcher(entry.getValue()).find(), entry.getKey());
        }
    }
}
