package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.file;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.config.ApolloOssRuntimeConfiguration;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.management.OssStorageConfigUpdateBO;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.runtime.OssPublishedRuntime;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 校验OSS固定Mapper语句、参数绑定及租约条件；不替代真实数据库锁验收。
 *
 * @author zhouxinlei
 * @see ManagedOssFileStorage
 * @since 2026-10-07
 */
class OssPersistenceMapperContractTest {

    private static final String NAMESPACE =
            "com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.";

    @Test
    void mapperXmlParsesAndPreservesLeaseAndOwnerPredicates() throws Exception {
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        for (String mapper :
                new String[]{
                        "OssUploadSessionMapper",
                        "OssStorageCheckTaskMapper",
                        "OssStorageConfigMapper",
                        "OssPublicationTargetMapper",
                        "OssPurposeBindingMapper"
                }) {
            String resource = "mapper/" + mapper + ".xml";
            try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
                assertThat(input).as(resource).isNotNull();
                new XMLMapperBuilder(
                        input, configuration, resource, configuration.getSqlFragments())
                        .parse();
            }
        }
        assertThat(sql(configuration, "OssUploadSessionMapper.claimSession"))
                .contains(
                        "tenant_id=?",
                        "owner_subject_id=?",
                        "version=?",
                        "expires_at>?",
                        "locked_until<?",
                        "fencing_token=fencing_token+1");
        assertThat(sql(configuration, "OssUploadSessionMapper.completeSession"))
                .contains("lock_owner=?", "version=?", "locked_until>?");
        assertThat(sql(configuration, "OssUploadSessionMapper.completeIncoming"))
                .contains(
                        "tenant_id = ?",
                        "owner_subject_id = ?",
                        "upload_mode = ?",
                        "status = ?",
                        "version=version + 1",
                        "cleanup_status = ?",
                        "lock_owner IS NULL",
                        "expires_at > ?");
        assertThat(sql(configuration, "OssUploadSessionMapper.queueIncomingCleanup"))
                .contains("attachment_id IS NULL", "locked_until<?");
        assertThat(sql(configuration, "OssUploadSessionMapper.finishCleanup"))
                .contains("cleanup_status=?")
                .doesNotContain("upload_mode='SERVER' AND status<>'COMPLETED'");
        assertThat(sql(configuration, "OssStorageCheckTaskMapper.completeCheck"))
                .contains("fencing_token=?", "lock_owner=?", "locked_until > ?");
        assertThat(sql(configuration, "OssStorageCheckTaskMapper.findLatestBucketCheck"))
                .contains("config_revision=?", "operation_type IN", "ORDER BY id DESC LIMIT 1");
        assertThat(sql(configuration, "OssStorageConfigMapper.updateConfigurationVersion"))
                .contains("WHERE id=?");
        BoundSql configurationUpdate =
                configuration
                        .getMappedStatement(
                                NAMESPACE + "OssStorageConfigMapper.updateConfigurationVersion")
                        .getBoundSql(new OssStorageConfigUpdateBO());
        assertThat(configurationUpdate.getParameterMappings()).hasSize(18);
        assertThat(configurationUpdate.getParameterMappings())
                .allSatisfy(parameter -> assertThat(parameter.getProperty()).startsWith("bo."));
        assertThat(sql(configuration, "OssPublicationTargetMapper.updateManagedTarget"))
                .contains("WHERE id=? AND version=?");
        assertThat(sql(configuration, "OssPublicationTargetMapper.findDispatchableTargets"))
                .contains(
                        "last_allocated_version>last_verified_version", "service_code IS NOT NULL");
        Map<String, Object> transition = new HashMap<>();
        transition.put(
                "status",
                com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssUploadSessionStatusEnum
                        .COMPLETING);
        BoundSql typedTransition =
                configuration
                        .getMappedStatement(NAMESPACE + "OssUploadSessionMapper.checkpointLease")
                        .getBoundSql(transition);
        assertThat(typedTransition.getParameterMappings().get(0).getProperty())
                .isEqualTo("status.code");
        assertThat(configuration.newMetaObject(transition).getValue("status.code"))
                .isEqualTo("COMPLETING");
        BoundSql incoming =
                configuration
                        .getMappedStatement(NAMESPACE + "OssUploadSessionMapper.completeIncoming")
                        .getBoundSql(new HashMap<String, Object>());
        assertThat(incoming.getParameterMappings())
                .extracting("property")
                .contains(
                        "state.uploadStatusCompleted",
                        "state.uploadStatusInitiating",
                        "state.cleanupStatusNone",
                        "state.cleanupStatusDone",
                        "state.uploadModeServer");
    }

    @Test
    void ossAdaptersUseMappersInsteadOfJdbcOrInterpolatedSql() throws Exception {
        Path source =
                Paths.get(
                        "src/main/java/com/github/sparkzxl/oauth/administration/platform/infrastructure/oss");
        try (Stream<Path> files = Files.walk(source)) {
            for (Path file :
                    (Iterable<Path>)
                            files.filter(path -> path.toString().endsWith(".java"))::iterator) {
                String text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
                assertThat(text)
                        .as(file.toString())
                        .doesNotContain("JdbcTemplate", "jdbc.query", "jdbc.update");
            }
        }
        Path mappings = Paths.get("src/main/resources/mapper");
        assertThat(Files.exists(mappings.resolve("OssPublicationTenantMapper.xml"))).isFalse();
        assertThat(Files.exists(mappings.resolve("OssPublicationConfigMapper.xml"))).isFalse();
        for (String name :
                new String[]{
                        "OssUploadSessionMapper",
                        "OssStorageCheckTaskMapper",
                        "OssStorageConfigMapper",
                        "OssPublicationTargetMapper",
                        "OssPurposeBindingMapper"
                }) {
            String xml =
                    new String(
                            Files.readAllBytes(mappings.resolve(name + ".xml")),
                            StandardCharsets.UTF_8);
            assertThat(xml)
                    .as(name)
                    .doesNotContain("${", "<![CDATA[", "<bind", "SELECT *");
            if (name.equals("OssPublicationTargetMapper")) {
                assertThat(xml)
                        .as(name)
                        .doesNotContain(
                                "sys_oss_publication_tenant",
                                "sys_oss_publication_config",
                                "sys_oss_config_publication");
            }
            if (!name.equals("OssPublicationTargetMapper")) {
                assertThat(xml)
                        .as(name)
                        .doesNotContain(
                                "'COMPLETED'",
                                "'INITIATING'",
                                "'FAILED'",
                                "'PENDING'",
                                "'RUNNING'",
                                "'SUCCEEDED'",
                                "'SERVER'",
                                "'VERIFY_BUCKET'",
                                "'CREATE_BUCKET'");
            }
        }
    }

    @Test
    void uploadRoutesAndRuntimeHealthBeanRemainAvailable() throws Exception {
        Class<?> controller =
                com.github.sparkzxl.oauth.administration.platform.interfaces.FileChunkController.class;
        assertThat(
                controller
                        .getMethod(
                                "checkFileByMd5",
                                String.class,
                                javax.servlet.http.HttpServletRequest.class)
                        .getAnnotation(
                                org.springframework.web.bind.annotation.GetMapping.class)
                        .value())
                .containsExactly("/multipart/check");
        assertThat(
                controller
                        .getMethod(
                                "downloadMultipartFile",
                                Long.class,
                                javax.servlet.http.HttpServletRequest.class,
                                javax.servlet.http.HttpServletResponse.class)
                        .getAnnotation(
                                org.springframework.web.bind.annotation.GetMapping.class)
                        .value())
                .containsExactly("/download/{id}");
        assertThat(
                ApolloOssRuntimeConfiguration.class
                        .getMethod("apolloOssRuntimeHealth", OssPublishedRuntime.class)
                        .getAnnotation(org.springframework.context.annotation.Bean.class))
                .isNotNull();
    }

    private String sql(MybatisConfiguration configuration, String statement) {
        Map<String, Object> parameters = new HashMap<>();
        if ("OssStorageCheckTaskMapper.findLatestBucketCheck".equals(statement)) {
            parameters.put("configId", 1L);
            parameters.put("revision", 1L);
            parameters.put("operations", Arrays.asList("VERIFY_BUCKET", "CREATE_BUCKET"));
        }
        return configuration
                .getMappedStatement(NAMESPACE + statement)
                .getBoundSql(parameters)
                .getSql()
                .replaceAll("\\s+", " ")
                .trim();
    }
}
