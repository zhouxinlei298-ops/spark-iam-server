package com.github.sparkzxl.oauth.administration.principal.infrastructure.repository;

import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** 显式指定本机隔离端口后执行 mysql 恢复数据库语义矩阵。 */
@EnabledIfSystemProperty(named = "publicAccount.mysqlPort", matches = "[0-9]+")
class PublicAccountRecoveryMysqlTest extends PublicAccountRecoveryDatabaseTest {
    @Override
    protected String product() {
        return "mysql";
    }
}
