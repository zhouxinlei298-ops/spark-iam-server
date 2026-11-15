package com.github.sparkzxl.oauth.architecture;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 宿主生产源码格式契约（Q02）。
 *
 * <p>宿主生产源码不得新增行尾空白或 Tab 缩进；超长行采用存量基线 + 不得新增。
 * 新增宿主模块时在 {@link #MODULES} 登记。</p>
 */
class FormatContractTest {

    /** 宿主模块与测试工作目录相对的源码根。 */
    /** 宿主超长行存量基线。 */
    private static final Path LINE_BASELINE =
            Paths.get("src/test/resources/format-line-length-baseline.txt");

    private static final String[][] MODULES = {
            {"authorization-server", "src/main/java"},
            {"user-web-bff", "../user-web-bff/src/main/java"},
            {"shared-kernel", "../shared-kernel/src/main/java"},
            {"security-crypto", "../security-crypto/src/main/java"},
            {"data-protection-adapter", "../data-protection-adapter/src/main/java"},
            {"code-generator", "../code-generator/src/main/java"},
            {"administration-api", "../integrations/administration-api/src/main/java"},
            {"administration-client-dubbo", "../integrations/administration-client-dubbo/src/main/java"},
            {"administration-client-http", "../integrations/administration-client-http/src/main/java"},
            {"administration-spring-boot-starter", "../integrations/administration-spring-boot-starter/src/main/java"}
    };

    @Test
    void productionSourcesHaveNoTrailingWhitespaceOrTabs() throws IOException {
        List<String> trailing = new ArrayList<>();
        List<String> tabs = new ArrayList<>();
        int scanned = 0;
        for (String[] module : MODULES) {
            Path root = Paths.get(module[1]);
            assertTrue(Files.isDirectory(root), "缺失受管源码根: " + root);
            List<Path> files;
            try (Stream<Path> walk = Files.walk(root)) {
                files = walk.filter(path -> path.toString().endsWith(".java"))
                        .sorted()
                        .collect(Collectors.toList());
            }
            scanned += files.size();
            for (Path file : files) {
                String key = module[0] + "/" + root.relativize(file).toString().replace('\\', '/');
                boolean trailingFound = false;
                boolean tabFound = false;
                for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                    if (line.endsWith(" ") || line.endsWith("\t")) {
                        trailingFound = true;
                    }
                    if (line.startsWith("\t")) {
                        tabFound = true;
                    }
                }
                if (trailingFound) {
                    trailing.add(key);
                }
                if (tabFound) {
                    tabs.add(key);
                }
            }
        }

        assertFalse(scanned == 0, "宿主生产源码扫描集不能为空");
        assertTrue(trailing.isEmpty(), "宿主生产源码不得有行尾空白: " + trailing);
        assertTrue(tabs.isEmpty(), "宿主生产源码不得使用 Tab 缩进: " + tabs);
    }

    @Test
    void productionSourcesDoNotAddOverlongLineFiles() throws IOException {
        Set<String> baseline = new LinkedHashSet<>();
        for (String line : Files.readAllLines(LINE_BASELINE, StandardCharsets.UTF_8)) {
            String value = line.trim();
            if (!value.isEmpty() && !value.startsWith("#")) {
                baseline.add(value);
            }
        }
        List<String> unexpected = new ArrayList<>();
        for (String[] module : MODULES) {
            Path root = Paths.get(module[1]);
            List<Path> files;
            try (Stream<Path> walk = Files.walk(root)) {
                files = walk.filter(path -> path.toString().endsWith(".java"))
                        .sorted()
                        .collect(Collectors.toList());
            }
            for (Path file : files) {
                String key = module[0] + "/" + root.relativize(file).toString().replace('\\', '/');
                boolean overlong = Files.readAllLines(file, StandardCharsets.UTF_8).stream()
                        .anyMatch(line -> line.length() > 120);
                if (overlong && !baseline.contains(key)) {
                    unexpected.add(key);
                }
            }
        }
        assertTrue(unexpected.isEmpty(), "新增超过 120 字符的文件: " + unexpected);
    }
}
