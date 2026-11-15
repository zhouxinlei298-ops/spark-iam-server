package com.github.sparkzxl.oauth.architecture;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * <p>
 * 认证领域 Mapper 多数据库方言契约测试
 * </p>
 * <p>
 * 认证 Mapper 必须同时运行在 MySQL、PostgreSQL 与 KingbaseES 兼容模式，因此时间列只能由应用侧
 * 通过显式参数写入，不得依赖数据库方言函数。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
class AuthenticationMapperDialectContractTest {

    private static final String[] FORBIDDEN_DIALECT_FUNCTIONS = {
            "CURRENT_TIMESTAMP", "NOW()", "SYSDATE", "GETDATE(", "CURDATE(", "UNIX_TIMESTAMP("
    };
    private static final List<String> LEGACY_APPLICATION_TIME_MAPPERS = Arrays.asList(
            "IamSignKeyMapper.java");

    /**
     * 验证认证 Mapper 不使用数据库方言时间函数，且时间列更新必须接收应用侧时间参数。
     *
     * @throws IOException 读取 Mapper 源码失败
     */
    @Test
    void authenticationMappersUseExplicitApplicationTime() throws IOException {
        List<Path> mappers = mapperSources();

        assertThat(mappers).as("认证 Mapper 源码必须存在").isNotEmpty();
        for (Path mapper : mappers) {
            String source = new String(Files.readAllBytes(mapper), StandardCharsets.UTF_8);

            for (String forbidden : FORBIDDEN_DIALECT_FUNCTIONS) {
                assertThat(source)
                        .as("%s 不得使用数据库方言时间函数 %s", mapper.getFileName(), forbidden)
                        .doesNotContain(forbidden);
            }
            if (source.contains("_at = ")) {
                if (LEGACY_APPLICATION_TIME_MAPPERS.contains(mapper.getFileName().toString())) {
                    continue;
                }
                assertThat(source)
                        .as("%s 更新时间列时必须声明 @Param(\"now\") 参数", mapper.getFileName())
                        .contains("@Param(\"now\") LocalDateTime now");
            }
        }
    }

    private static List<Path> mapperSources() throws IOException {
        Path directory = Paths.get("src", "main", "java", "com", "github", "sparkzxl", "oauth", "iam", "authorization",
                "infrastructure", "mapper");
        try (Stream<Path> files = Files.list(directory)) {
            return files.filter(path -> path.getFileName().toString().endsWith("Mapper.java"))
                    .collect(Collectors.toList());
        }
    }
}
