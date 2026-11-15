package com.github.sparkzxl.oauth.architecture;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.*;
import static org.junit.jupiter.api.Assertions.*;

/** 管理 SDK 源码守卫共用扫描器，不加载发布包或放宽内部依赖基线。 */
final class AdministrationApiSourceSupport {
    static final Path API = Paths.get("../integrations/administration-api/src/main/java");
    static final String ROOT = "com.github.sparkzxl.integration.admin" + ".api.";
    private AdministrationApiSourceSupport() { }
    static Map<Path, String> sources(Path root) throws IOException {
        Map<Path, String> result = new TreeMap<>();
        try (Stream<Path> walk = Files.walk(root)) {
            for (Path path : walk.filter(p -> p.toString().endsWith(".java")).collect(Collectors.toList())) {
                result.put(path, new String(Files.readAllBytes(path), StandardCharsets.UTF_8));
            }
        }
        assertFalse(result.isEmpty(), "source guard must not silently accept an empty tree: " + root);
        return result;
    }
    static String packageName(String source) {
        Matcher matcher = Pattern.compile("(?m)^package ([^;]+);").matcher(source);
        assertTrue(matcher.find(), "missing package declaration");
        return matcher.group(1);
    }
    static List<String> imports(String source) {
        List<String> result = new ArrayList<>();
        Matcher matcher = Pattern.compile("(?m)^import (?:static )?([^;]+);").matcher(source);
        while (matcher.find()) { result.add(matcher.group(1)); }
        return result;
    }
    static String resource(String name) {
        if (!name.startsWith(ROOT)) { return ""; }
        String[] parts = name.substring(ROOT.length()).split("\\.");
        return parts.length < 2 ? "" : parts[0] + "." + parts[1];
    }
}
