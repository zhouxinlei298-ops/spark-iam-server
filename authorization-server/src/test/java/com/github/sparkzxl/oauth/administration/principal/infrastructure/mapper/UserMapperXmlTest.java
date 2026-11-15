package com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.session.Configuration;
import com.github.sparkzxl.oauth.administration.principal.domain.query.RbacEnterpriseCriteria;
import com.github.sparkzxl.oauth.administration.principal.domain.query.RbacMatchMode;
import com.github.sparkzxl.oauth.administration.principal.domain.query.RbacOrganizationCriteria;
import com.github.sparkzxl.oauth.administration.principal.domain.query.RbacOrganizationRoleCriteria;
import com.github.sparkzxl.oauth.administration.principal.domain.query.RbacOrganizationRoleStationCriteria;
import com.github.sparkzxl.oauth.administration.principal.domain.query.Rbac0Criteria;
import com.github.sparkzxl.oauth.administration.principal.domain.query.Rbac1Criteria;
import com.github.sparkzxl.oauth.administration.principal.domain.query.Rbac2Criteria;
import com.github.sparkzxl.oauth.administration.principal.domain.query.RbacDataCriteria;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.handler.LongToStringTypeHandler;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * 校验 RBAC 分页动态 SQL 由 Mapper XML 生成。
 *
 * <p>测试重点包括可选条件、同组织约束、租户条件、权限模型条件和参数绑定边界。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-22
 * @see UserMapper
 */
class UserMapperXmlTest {

    private static final String STATEMENT_ID =
            "com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.UserMapper.selectRbacPage";

    private static MappedStatement statement;

    @BeforeAll
    static void loadMapperXml() throws Exception {
        Configuration configuration = new Configuration();
        configuration.setMapUnderscoreToCamelCase(true);
        try (InputStream inputStream = Resources.getResourceAsStream("mapper/UserMapper.xml")) {
            new XMLMapperBuilder(inputStream, configuration, "mapper/UserMapper.xml",
                    configuration.getSqlFragments()).parse();
        }
        statement = configuration.getMappedStatement(STATEMENT_ID);
    }

    @Test
    void rbac0BuildsOrganizationEnterpriseRoleAndStationExists() {
        RbacDataCriteria query = RbacDataCriteria.builder()
                .rbacModel("RBAC0")
                .rbac0(Rbac0Criteria.builder()
                        .organization(RbacOrganizationCriteria.builder().organizationId(9L).organizationName("研发").build())
                        .enterprise(RbacEnterpriseCriteria.builder().socialCreditCode("CODE").enterpriseName("企业").build())
                        .roleIdList(Arrays.asList(7L, 8L))
                        .stationIdList(Collections.singletonList(11L))
                        .build())
                .build();

        String sql = boundSql(query, null);
        BoundSql boundSql = boundSqlObject(query, null);

        assertThat(sql).contains("u.tenant_id = ?")
                .contains("u.rbac_model = ?")
                .contains("o.id = ?")
                .contains("o.label LIKE CONCAT('%', ?, '%')")
                .contains("e.social_credit_code = urr.relation_id")
                .containsOnlyOnce("FROM sys_organization o")
                .containsOnlyOnce("INNER JOIN sys_enterprise e")
                .contains("urr.relation_id = ?")
                .contains("urr.relation_type = 'role'")
                .contains("urr.organization_id = 0")
                .contains("relation_id IN ( ? , ? )")
                .contains("urr.relation_type = 'station'")
                .contains("relation_id IN ( ? )")
                .contains("tenant_id = ?")
                .endsWith("ORDER BY u.created_at DESC")
                .doesNotContain("CONCAT('',")
                .doesNotContain("IN ('7,8')");
        assertThat(boundSql.getParameterMappings())
                .filteredOn(mapping -> mapping.getTypeHandler() instanceof LongToStringTypeHandler)
                .hasSize(3);
        assertThat(countPlaceholders(sql)).isGreaterThanOrEqualTo(9);
    }

    @Test
    void rbac0AllowsOptionalOrganizationAndEnterpriseFields() {
        RbacDataCriteria organizationIdOnly = RbacDataCriteria.builder()
                .rbacModel("RBAC0")
                .rbac0(Rbac0Criteria.builder()
                        .organization(RbacOrganizationCriteria.builder().organizationId(9L).build())
                        .build())
                .build();
        assertThat(boundSql(organizationIdOnly, null))
                .contains("o.id = ?")
                .doesNotContain("o.label LIKE")
                .doesNotContain("sys_enterprise");

        RbacDataCriteria organizationNameOnly = RbacDataCriteria.builder()
                .rbacModel("RBAC0")
                .rbac0(Rbac0Criteria.builder()
                        .organization(RbacOrganizationCriteria.builder().organizationName("研发").build())
                        .build())
                .build();
        assertThat(boundSql(organizationNameOnly, null))
                .contains("o.label LIKE CONCAT('%', ?, '%')")
                .doesNotContain("o.id = ?")
                .doesNotContain("sys_enterprise");

        RbacDataCriteria enterpriseNameOnly = RbacDataCriteria.builder()
                .rbacModel("RBAC0")
                .rbac0(Rbac0Criteria.builder()
                        .enterprise(RbacEnterpriseCriteria.builder().enterpriseName("企业").build())
                        .build())
                .build();
        assertThat(boundSql(enterpriseNameOnly, null))
                .contains("sys_enterprise")
                .contains("e.enterprise_name LIKE CONCAT('%', ?, '%')")
                .doesNotContain("o.id = ?")
                .doesNotContain("urr.relation_id = ?");
    }

    @Test
    void rbac1AnyJoinsGroupsWithOr() {
        RbacDataCriteria query = RbacDataCriteria.builder()
                .rbacModel("RBAC1")
                .rbac1(Rbac1Criteria.builder()
                        .organizationList(Arrays.asList(
                                RbacOrganizationRoleCriteria.builder()
                                        .organization(RbacOrganizationCriteria.builder().organizationId(9L).build())
                                        .roleIdList(Collections.singletonList(7L))
                                        .build(),
                                RbacOrganizationRoleCriteria.builder()
                                        .organization(RbacOrganizationCriteria.builder().organizationId(10L).build())
                                        .roleIdList(Collections.singletonList(8L))
                                        .build()))
                        .organizationMatchMode(RbacMatchMode.ANY)
                        .build())
                .build();

        String sql = boundSql(query, null);

        assertThat(sql).contains(") OR (")
                .contains("o.id = ?")
                .contains("relation_id IN ( ? )")
                .endsWith("ORDER BY u.created_at DESC");
    }

    @Test
    void rbac1AllRequiresEveryOrganizationRoleGroup() {
        RbacDataCriteria query = RbacDataCriteria.builder()
                .rbacModel("RBAC1")
                .rbac1(Rbac1Criteria.builder()
                        .organizationList(Arrays.asList(
                                RbacOrganizationRoleCriteria.builder()
                                        .organization(RbacOrganizationCriteria.builder().organizationId(9L).build())
                                        .roleIdList(Collections.singletonList(7L))
                                        .build(),
                                RbacOrganizationRoleCriteria.builder()
                                        .organization(RbacOrganizationCriteria.builder().organizationId(10L).build())
                                        .roleIdList(Collections.singletonList(8L))
                                        .build()))
                        .organizationMatchMode(RbacMatchMode.ALL)
                        .build())
                .build();

        String sql = boundSql(query, null);

        assertThat(sql).contains(") AND (")
                .doesNotContain(") OR (")
                .contains("o.id = ?")
                .endsWith("ORDER BY u.created_at DESC");
    }

    @Test
    void rbac2ConstrainsRoleAndStationInTheSameOrganization() {
        RbacDataCriteria query = RbacDataCriteria.builder()
                .rbacModel("RBAC2")
                .rbac2(Rbac2Criteria.builder()
                        .dataList(Collections.singletonList(RbacOrganizationRoleStationCriteria.builder()
                                .organization(RbacOrganizationCriteria.builder().organizationId(9L).build())
                                .roleIdList(Collections.singletonList(7L))
                                .stationIdList(Collections.singletonList(11L))
                                .build()))
                        .organizationMatchMode(RbacMatchMode.ANY)
                        .build())
                .build();

        String sql = boundSql(query, null);

        assertThat(sql).contains("o.id = ?")
                .contains("urr.relation_type = 'role'")
                .contains("urr.relation_type = 'station'")
                .contains("role_relation.organization_id = urr.organization_id")
                .contains("urr.organization_id > 0")
                .contains("role_relation.relation_id IN ( ? )")
                .contains("urr.relation_id IN ( ? )")
                .endsWith("ORDER BY u.created_at DESC");
    }

    @Test
    void basicWrapperIsEmbeddedWithoutEmptyCondition() {
        QueryWrapper<User> queryWrapper = new QueryWrapper<User>().eq("u.status", Boolean.TRUE);
        RbacDataCriteria query = RbacDataCriteria.builder()
                .rbacModel("RBAC0")
                .rbac0(Rbac0Criteria.builder()
                        .organization(RbacOrganizationCriteria.builder().organizationId(9L).build())
                        .build())
                .build();

        String sql = boundSql(query, queryWrapper);

        assertThat(sql).contains("WHERE u.is_delete = 0 AND u.tenant_id = ? AND u.rbac_model = ? AND ((u.status = ?))")
                .contains("o.id = ?")
                .doesNotContain("AND ()")
                .endsWith("ORDER BY u.created_at DESC");
    }

    @Test
    void emptyWrapperKeepsOnlyRbacCondition() {
        RbacDataCriteria query = RbacDataCriteria.builder()
                .rbacModel("RBAC0")
                .rbac0(Rbac0Criteria.builder()
                        .enterprise(RbacEnterpriseCriteria.builder().socialCreditCode("CODE").build())
                        .build())
                .build();

        String sql = boundSql(query, new QueryWrapper<>());

        assertThat(sql).contains("WHERE u.is_delete = 0")
                .doesNotContain("AND ()")
                .contains("urr.relation_id = ?")
                .endsWith("ORDER BY u.created_at DESC");
    }

    private String boundSql(RbacDataCriteria rbac, QueryWrapper<?> queryWrapper) {
        return boundSqlObject(rbac, queryWrapper).getSql().replaceAll("\\s+", " ").trim();
    }

    private BoundSql boundSqlObject(RbacDataCriteria rbac, QueryWrapper<?> queryWrapper) {
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("rbac", rbac);
        parameters.put("tenantId", "tenant-1");
        parameters.put(Constants.WRAPPER, queryWrapper);
        return statement.getBoundSql(parameters);
    }

    private int countPlaceholders(String sql) {
        int count = 0;
        for (int index = sql.indexOf('?'); index >= 0; index = sql.indexOf('?', index + 1)) {
            count++;
        }
        return count;
    }
}
