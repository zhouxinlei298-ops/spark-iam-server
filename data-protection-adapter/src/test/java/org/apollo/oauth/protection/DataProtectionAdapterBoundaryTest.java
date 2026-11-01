package org.apollo.oauth.protection;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Stream;
import org.apache.ibatis.annotations.Mapper;
import org.apollo.oauth.protection.infrastructure.config.DataProtectionAdapterConfiguration;
import org.apollo.oauth.protection.infrastructure.config.DataProtectionAdapterProperties;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.context.properties.ConfigurationProperties;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * adapter 模块边界与装配契约测试。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
class DataProtectionAdapterBoundaryTest {

    @Test
    void declaresExplicitAdapterMapperScanAndCentralProperties() {
        MapperScan mapperScan = org.apollo.oauth.protection.infrastructure.config.DataProtectionAdapterConfiguration.class
                .getAnnotation(MapperScan.class);

        assertThat(mapperScan).isNotNull();
        assertThat(mapperScan.basePackages())
                .containsExactly("org.apollo.oauth.protection.infrastructure.mapper");
        assertThat(mapperScan.annotationClass()).isEqualTo(Mapper.class);
        assertThat(org.apollo.oauth.protection.infrastructure.config.DataProtectionAdapterProperties.class
                .getAnnotation(ConfigurationProperties.class)).isNotNull();
    }

    @Test
    void doesNotDependOnAuthorizationServerOrHostBusinessPackages() throws IOException {
        Path sourceRoot = Paths.get("src", "main", "java");
        try (Stream<Path> sources = Files.walk(sourceRoot)) {
            List<String> imports = sources
                    .filter(path -> path.toString().endsWith(".java"))
                    .flatMap(this::readImports)
                    .collect(java.util.stream.Collectors.toList());

            assertThat(imports)
                    .doesNotContain("org.apollo.oauth.authorization",
                            "org.apollo.oauth.administration",
                            "org.apollo.oauth.iam",
                            "org.apollo.oauth.bootstrap");
        }
    }

    @Test
    void rootReactorAndAuthorizationServerDependencyDirectionRemainFixed() throws IOException {
        String rootPom = readFile(Paths.get("..", "pom.xml"));
        String adapterPom = readFile(Paths.get("pom.xml"));
        String authorizationPom = readFile(Paths.get("..", "authorization-server", "pom.xml"));

        assertThat(rootPom).contains("<module>data-protection-adapter</module>");
        assertThat(adapterPom)
                .contains("<artifactId>data-protection-adapter</artifactId>")
                .contains("<artifactId>apollo-data-protection-embedded</artifactId>")
                .doesNotContain("<artifactId>authorization-server</artifactId>");
        assertThat(authorizationPom)
                .contains("<artifactId>data-protection-adapter</artifactId>")
                .contains("<artifactId>apollo-data-protection-embedded</artifactId>");
    }

    private Stream<String> readImports(Path path) {
        try {
            return Files.lines(path)
                    .map(String::trim)
                    .filter(line -> line.startsWith("import "))
                    .map(line -> line.substring("import ".length(), line.length() - 1));
        } catch (IOException ex) {
            throw new IllegalStateException("无法读取模块源文件: " + path, ex);
        }
    }

    private String readFile(Path path) throws IOException {
        return new String(Files.readAllBytes(path), java.nio.charset.StandardCharsets.UTF_8);
    }
}
