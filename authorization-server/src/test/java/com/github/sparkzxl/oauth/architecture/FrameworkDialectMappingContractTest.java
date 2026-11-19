package com.github.sparkzxl.oauth.architecture;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.pagination.DialectFactory;
import com.baomidou.mybatisplus.extension.plugins.pagination.dialects.IDialect;
import com.baomidou.mybatisplus.extension.plugins.pagination.dialects.PostgreDialect;
import com.baomidou.mybatisplus.extension.plugins.pagination.DialectModel;
import com.baomidou.mybatisplus.extension.toolkit.JdbcUtils;
import com.github.sparkzxl.mybatis.config.MybatisDatabaseIdConfig;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.apache.ibatis.mapping.DatabaseIdProvider;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * <p>
 * 框架层多方言映射契约测试
 * </p>
 * <p>
 * spark-iam-server 不引入按数据库分包的 Mapper 插件机制，多方言运行时语义收敛在
 * sparkzxl 框架层的两条隐式链路上：
 * </p>
 * <ol>
 * <li>{@code DatabaseProductName → databaseId}：{@link MybatisDatabaseIdConfig} 注册的
 * {@code VendorDatabaseIdProvider}，关键映射为 {@code KingbaseES → pg}（金仓任意兼容模式
 * 均按 pg 变体执行，与 xxl-job / nacos 侧适配模式对齐）；</li>
 * <li>{@code JDBC URL → MyBatis-Plus 分页 DbType}：框架未显式配置 db-type 时由 MP 按连接
 * URL 推断，{@code jdbc:kingbase8://} 推断为 {@code DbType.KINGBASE_ES}，在 MP 3.5.3 中
 * 固定映射 {@link PostgreDialect}（{@code LIMIT ? OFFSET ?} 分页语义）。</li>
 * </ol>
 * <p>
 * 本测试锁定这两条链路的关键映射，防止 sparkzxl 基线升级（BOM
 * {@code sparkzxl-dependencies 2.0.x}）时映射静默漂移；漂移后果是 KingbaseES 部署回退到
 * mysql 变体或错误的分页语法。它是静态契约锁定，不替代 AGENTS.md 要求的真机
 * MySQL / PostgreSQL 双数据库接受证据，也不替代金仓增量按目标库的独立验收
 * （见 {@code scripts/sql/v2/kingbase-verification-checklist.md}）。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-11-18 00:00:00
 */
class FrameworkDialectMappingContractTest {

    /**
     * 验证金仓产品名解析为 pg 方言变体。
     * <p>
     * 金仓 JDBC 的 {@code DatabaseProductName} 为 {@code KingbaseES}（V8R6 系），
     * 框架同时登记 {@code Kingbase} 旧形态；两者都必须解析为 {@code pg}，
     * 保证金仓任意兼容模式实例走 PG 语法变体。
     * </p>
     *
     * @throws SQLException 模拟元数据访问失败
     */
    @Test
    void kingbaseDatabaseProductNameResolvesToPg() throws SQLException {
        DatabaseIdProvider provider = new MybatisDatabaseIdConfig().databaseIdProvider();
        assertThat(provider.getDatabaseId(dataSourceWithProductName("KingbaseES")))
                .as("KingbaseES 产品名必须解析为 pg 变体")
                .isEqualTo("pg");
        assertThat(provider.getDatabaseId(dataSourceWithProductName("Kingbase")))
                .as("Kingbase 旧形态产品名必须解析为 pg 变体")
                .isEqualTo("pg");
    }

    /**
     * 验证 MySQL 与 PostgreSQL 产品名的基础映射不被改写。
     *
     * @throws SQLException 模拟元数据访问失败
     */
    @Test
    void mysqlAndPostgresqlProductNamesKeepBaselineMapping() throws SQLException {
        DatabaseIdProvider provider = new MybatisDatabaseIdConfig().databaseIdProvider();
        assertThat(provider.getDatabaseId(dataSourceWithProductName("MySQL")))
                .as("MySQL 产品名必须保持 mysql 变体")
                .isEqualTo("mysql");
        assertThat(provider.getDatabaseId(dataSourceWithProductName("PostgreSQL")))
                .as("PostgreSQL 产品名必须保持 pg 变体")
                .isEqualTo("pg");
    }

    /**
     * 验证未登记产品名回退为 null（命中无 databaseId 标注的全方言兜底语句）。
     * <p>
     * 该语义保证部署级覆盖（{@code mybatis-plus.data.database-id-overrides}）之外
     * 的未知数据库不会误挂变体，而是走方言中立语句。
     * </p>
     *
     * @throws SQLException 模拟元数据访问失败
     */
    @Test
    void unknownDatabaseProductNameFallsBackToNull() throws SQLException {
        DatabaseIdProvider provider = new MybatisDatabaseIdConfig().databaseIdProvider();
        assertThat(provider.getDatabaseId(dataSourceWithProductName("Oracle")))
                .as("未登记产品名必须回退 null，命中全方言兜底语句")
                .isNull();
    }

    /**
     * 验证框架数据源 URL 到 MP 分页 DbType 的推断锚点。
     * <p>
     * 框架 {@code mybatis-plus.data.db-type} 缺省（null）时，分页方言由连接 URL 自动推断；
     * 本断言锁定三种目标库 URL 的推断结果，防止驱动前缀变化导致推断漂移。
     * </p>
     */
    @Test
    void paginationDbTypeInfersFromJdbcUrl() {
        assertThat(JdbcUtils.getDbType("jdbc:mysql://127.0.0.1:3306/apollo_local_iam"))
                .as("MySQL URL 必须推断为 DbType.MYSQL")
                .isEqualTo(DbType.MYSQL);
        assertThat(JdbcUtils.getDbType("jdbc:postgresql://127.0.0.1:5432/apollo_local_iam"))
                .as("PostgreSQL URL 必须推断为 DbType.POSTGRE_SQL")
                .isEqualTo(DbType.POSTGRE_SQL);
        assertThat(JdbcUtils.getDbType("jdbc:kingbase8://127.0.0.1:54321/apollo_local_iam"))
                .as("金仓 URL 必须推断为 DbType.KINGBASE_ES")
                .isEqualTo(DbType.KINGBASE_ES);
    }

    /**
     * 验证 KINGBASE_ES 分页方言为 PostgreDialect（LIMIT/OFFSET 语义）。
     * <p>
     * MP 3.5.3 中 {@code DbType.KINGBASE_ES} 固定映射 {@link PostgreDialect}，
     * 与 {@code KingbaseES → pg} 的 databaseId 变体语义一致；若升级后该映射改变，
     * 金仓部署的分页语法与 pg 变体将同时漂移。
     * </p>
     */
    @Test
    void kingbasePaginationDbTypeUsesPostgresLimitOffsetDialect() {
        IDialect dialect = DialectFactory.getDialect(DbType.KINGBASE_ES);
        assertThat(dialect)
                .as("DbType.KINGBASE_ES 必须映射 PostgreDialect")
                .isInstanceOf(PostgreDialect.class);
        DialectModel model = dialect.buildPaginationSql("SELECT 1", 20, 10);
        assertThat(model.getDialectSql())
                .as("分页方言必须为 LIMIT ? OFFSET ? 形态（与 pg 变体及金仓双模式实测一致）")
                .isEqualTo("SELECT 1 LIMIT ? OFFSET ?");
    }

    /**
     * 构造返回指定 {@code DatabaseProductName} 的 DataSource 测试替身，
     * 复现 {@code VendorDatabaseIdProvider} 的真实判定路径（无真实数据库依赖）。
     *
     * @param productName 模拟的数据库产品名
     * @return 测试用 DataSource
     * @throws SQLException 模拟元数据访问失败
     */
    private DataSource dataSourceWithProductName(String productName) throws SQLException {
        DatabaseMetaData metaData = mock(DatabaseMetaData.class);
        when(metaData.getDatabaseProductName()).thenReturn(productName);
        Connection connection = mock(Connection.class);
        when(connection.getMetaData()).thenReturn(metaData);
        DataSource dataSource = mock(DataSource.class);
        when(dataSource.getConnection()).thenReturn(connection);
        return dataSource;
    }
}
