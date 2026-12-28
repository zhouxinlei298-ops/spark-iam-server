package com.github.sparkzxl.oauth.administration.oauth.infrastructure.repository;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

/** H2 verifies constraint concurrency, not MySQL migration/collation acceptance. */
class ApplicationGlobalIdConstraintTest {
    private JdbcDataSource database() throws Exception {
        JdbcDataSource source = new JdbcDataSource();
        source.setURL("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1");
        Path root = Paths.get("").toAbsolutePath();
        while (!Files.exists(root.resolve("init/apollo_dev_iam.sql"))
                && !Files.exists(root.resolve("init/dev/apollo_dev_iam.sql"))
                && !Files.exists(root.resolve("iam-deploy/spark-iam-server/dev/apollo_dev_iam.sql"))
                && !Files.exists(root.resolve("init/spark-iam-server-baseline-schema-mysql57.sql"))
                && !Files.exists(root.resolve("init/spark-iam-server-baseline-full-mysql57.sql"))) {
            root = root.getParent();
            if (root == null) {
                Assumptions.assumeTrue(false, "部署 SQL 基线文件缺失，跳过全局 id 唯一键契约验证");
                return null;
            }
        }
        Path baselinePath = Files.exists(root.resolve("init/spark-iam-server-baseline-schema-mysql57.sql"))
                ? root.resolve("init/spark-iam-server-baseline-schema-mysql57.sql")
                : Files.exists(root.resolve("init/spark-iam-server-baseline-full-mysql57.sql"))
                ? root.resolve("init/spark-iam-server-baseline-full-mysql57.sql")
                : Files.exists(root.resolve("init/apollo_dev_iam.sql"))
                ? root.resolve("init/apollo_dev_iam.sql")
                : Files.exists(root.resolve("init/dev/apollo_dev_iam.sql"))
                ? root.resolve("init/dev/apollo_dev_iam.sql")
                : root.resolve("iam-deploy/spark-iam-server/dev/apollo_dev_iam.sql");
        String baseline = new String(Files.readAllBytes(baselinePath), StandardCharsets.UTF_8);
        String namespaceKey = "UNIQUE KEY `uk_application_app_id` (`app_id`)";
        assertThat(baseline).contains(namespaceKey);
        try (Connection connection = source.getConnection()) {
            connection.createStatement().execute("CREATE TABLE sys_application (tenant_id VARCHAR(100), id BIGINT, "
                    + "app_id VARCHAR(100), is_delete INT, PRIMARY KEY(tenant_id,id), " + namespaceKey + ")");
        }
        return source;
    }

    private boolean insert(JdbcDataSource source, String tenant, int deleted) throws SQLException {
        try (Connection connection = source.getConnection(); PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO sys_application (tenant_id,id,app_id,is_delete) VALUES (?,1,'shared-id',?)")) {
            statement.setString(1, tenant);
            statement.setInt(2, deleted);
            statement.executeUpdate();
            return true;
        } catch (SQLException exception) {
            if ("23505".equals(exception.getSQLState())) return false;
            throw exception;
        }
    }

    @Test
    void deletedApplicationStillReservesIdAcrossTenants() throws Exception {
        JdbcDataSource source = database();
        assertThat(insert(source, "old-tenant", 1)).isTrue();
        assertThat(insert(source, "new-tenant", 0)).isFalse();
    }

    @Test
    void simultaneousCrossTenantCreatesHaveExactlyOneWinner() throws Exception {
        JdbcDataSource source = database();
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<Boolean> first = pool.submit(() -> { ready.countDown(); start.await(); return insert(source, "tenant-a", 0); });
            Future<Boolean> second = pool.submit(() -> { ready.countDown(); start.await(); return insert(source, "tenant-b", 0); });
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            assertThat((first.get(5, TimeUnit.SECONDS) ? 1 : 0) + (second.get(5, TimeUnit.SECONDS) ? 1 : 0)).isEqualTo(1);
        } finally {
            start.countDown();
            pool.shutdownNow();
        }
    }
}
