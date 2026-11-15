package com.github.sparkzxl.oauth.administration.principal.infrastructure.repository;

import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** 显式隔离端口下执行真实数据库操作记录矩阵。 */
@EnabledIfSystemProperty(named = "publicAccount.postgresPort", matches = "[0-9]+")
class PublicAccountOperationPostgresTest extends PublicAccountOperationDatabaseTest {
    @Override
    protected String product() {
        return "postgresql";
    }
}
