package com.github.sparkzxl.oauth.architecture;

import java.io.IOException;
import org.junit.jupiter.api.Test;

class DomainLayerDependencyArchitectureTest {
    /** 2026-11-01 measured debt: 2026-10-31 baseline 579, minus 3 entries removed with the tenant auth-page asset CRUD stack, minus 2 paid by the password block list in-memory check (051 R7), plus 1 registered auth-page appearance cache key edge (e2cddcc); 0013 M1 knowledge verifier adapter edge is not counted (infrastructure→application is the sanctioned direction, no debt entry); each named consumer/target has a reason and removal condition in TSV. 001 演练 B 方案（2026-11-22）+6：租户初始化模板数据化引入 entity 直依（Loader/Repository/Controller→TenantBootstrapTemplate）与分组存在性校验（PrincipalDefaultsService/Role/Station→RoleGroup/StationGroup），每条带理由与移除条件。2026-11-30：principal 模板管理服务化，TenantInfoController 两条 entity 直依还清，改由 TenantBootstrapTemplateManageService 承接一条（583→582）。2026-12-13：补登 0007 主体提交（ba7559d）引入但未登记的 OssAttachmentAccessController→OssAttachmentAccessTicketSigner interfaces→infrastructure 边一条（582→583），登记同时显式化移除条件。 */
    private static final int CALIBRATED_DEPENDENCY_EDGES = 583;
    @Test
    void existingDebtMustBeExplicitAndCannotGrow() throws IOException {
        ConsolidationArchitectureSupport.assertDebt("layer", CALIBRATED_DEPENDENCY_EDGES);
    }
}
