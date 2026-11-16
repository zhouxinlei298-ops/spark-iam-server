package com.github.sparkzxl.oauth.architecture;

import java.io.IOException;
import org.junit.jupiter.api.Test;

class SharedOwnershipArchitectureTest {
    /** 2026-11-16 debt paid: shared 接口 ApplicationCacheService 随 PlatformCache* 家族迁出 shared 领域，TSV 条目已删除。 */
    private static final int CALIBRATED_DEPENDENCY_EDGES = 0;
    @Test
    void existingDebtMustBeExplicitAndCannotGrow() throws IOException {
        ConsolidationArchitectureSupport.assertDebt("shared", CALIBRATED_DEPENDENCY_EDGES);
    }
}
