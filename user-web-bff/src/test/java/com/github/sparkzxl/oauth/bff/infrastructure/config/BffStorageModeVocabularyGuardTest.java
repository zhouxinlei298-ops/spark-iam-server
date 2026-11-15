package com.github.sparkzxl.oauth.bff.infrastructure.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * BFF 存储模式词汇守卫（K06）。
 *
 * <p>存储模式枚举已由 {@code IN_MEMORY} 更名为 {@code MEMORY}。本测试只扫描 {@code user-web-bff}
 * 自身的生产源码和资源，防止旧标识或旧配置值回流；不扫描测试源码，避免把迁移说明和反例写死成违规。</p>
 *
 * <p>当前没有豁免项。确需豁免时必须在测试内写明文件、原因和失效条件，并保持最小范围。</p>
 */
class BffStorageModeVocabularyGuardTest {

    private static final Path MAIN_JAVA = Paths.get("src/main/java");
    private static final Path MAIN_RESOURCES = Paths.get("src/main/resources");

    /** 匹配生效的 {@code storage-mode} 旧值；行尾注释允许存在。 */
    private static final Pattern LEGACY_STORAGE_MODE_VALUE = Pattern.compile(
            "(?i)storage-mode\\s*[:=]\\s*[\"']?in-memory[\"']?\\s*(?:#.*)?$");

    @Test
    void mainSourcesDoNotUseRetiredStorageModeVocabulary() throws IOException {
        List<Path> sources = files(MAIN_JAVA, ".java");
        // 防止工作目录或路径变化导致扫描集为空、守卫被空跑通过。
        assertThat(sources)
                .as("BFF 生产源码扫描集不能为空")
                .isNotEmpty();

        List<String> violations = new ArrayList<>();
        for (Path file : sources) {
            String source = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
            if (source.contains("StorageMode.IN_MEMORY")) {
                violations.add(file + " uses StorageMode.IN_MEMORY");
            }
            if (source.contains("isInMemory()")) {
                violations.add(file + " calls isInMemory(); use isMemory()");
            }
        }

        assertThat(violations)
                .as("BFF 生产源码必须使用 Memory 词汇：StorageMode.MEMORY / isMemory()")
                .isEmpty();
    }

    @Test
    void configurationResourcesDoNotSelectLegacyInMemoryValue() throws IOException {
        List<String> violations = new ArrayList<>();
        for (Path file : files(MAIN_RESOURCES, ".yml", ".yaml", ".properties")) {
            List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
            for (int index = 0; index < lines.size(); index++) {
                String line = lines.get(index).trim();
                if (line.isEmpty() || line.startsWith("#") || line.startsWith("!")) {
                    continue;
                }
                if (LEGACY_STORAGE_MODE_VALUE.matcher(line).find()) {
                    violations.add(file + ":" + (index + 1)
                            + " selects legacy storage-mode=in-memory; use memory");
                }
            }
        }

        assertThat(violations)
                .as("BFF 配置资源不得再选择旧值 storage-mode=in-memory")
                .isEmpty();
    }

    private static List<Path> files(Path root, String... suffixes) throws IOException {
        if (!Files.exists(root)) {
            // 资源目录可以不存在；守卫只要求已存在的文件不违规。
            return Collections.emptyList();
        }
        try (Stream<Path> walk = Files.walk(root)) {
            return walk.filter(Files::isRegularFile)
                    .filter(path -> hasSuffix(path, suffixes))
                    .sorted()
                    .collect(Collectors.toList());
        }
    }

    private static boolean hasSuffix(Path path, String... suffixes) {
        String name = path.getFileName().toString();
        for (String suffix : suffixes) {
            if (name.endsWith(suffix)) {
                return true;
            }
        }
        return false;
    }
}
