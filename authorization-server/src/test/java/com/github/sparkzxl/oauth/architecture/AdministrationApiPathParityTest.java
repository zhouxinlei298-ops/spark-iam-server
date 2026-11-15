package com.github.sparkzxl.oauth.architecture;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** 对 HTTP 客户端覆盖的版本化 API，比较 HTTP verb 与路径，而不只比较常量名称。 */
class AdministrationApiPathParityTest {
    @Test
    void httpClientAndVersionedServerHaveExactlyTheSameRoutes() throws Exception {
        Path clients = Paths.get("../integrations/administration-client-http/src/main/java/com/github/sparkzxl/integration/admin/http");
        String registry = new String(Files.readAllBytes(clients.resolve("internal/AdministrationPaths.java")), StandardCharsets.UTF_8);
        Map<String, String> paths = new TreeMap<>();
        Matcher constants = Pattern.compile("public static final String (\\w+) = ROOT \\+ \"([^\"]+)\";").matcher(registry);
        while (constants.find()) { paths.put(constants.group(1), constants.group(2)); }
        assertFalse(paths.isEmpty());
        Set<String> clientRoutes = new TreeSet<>();
        Set<String> used = new TreeSet<>();
        Pattern call = Pattern.compile("executor\\.(get|post|delete)ForObject\\(\\s*(?:AdministrationPaths\\.expand\\()?\\s*AdministrationPaths\\.(\\w+)");
        for (Map.Entry<Path, String> source : AdministrationApiSourceSupport.sources(clients).entrySet()) {
            if (!source.getKey().getFileName().toString().startsWith("Http")) { continue; }
            Matcher calls = call.matcher(source.getValue());
            while (calls.find()) {
                assertTrue(paths.containsKey(calls.group(2)), source.getKey() + ": unknown path constant");
                used.add(calls.group(2));
                clientRoutes.add(calls.group(1).toUpperCase(Locale.ROOT) + " " + paths.get(calls.group(2)));
            }
        }
        assertEquals(paths.keySet(), used, "unused paths or unscanned invocation shapes must be reviewed");
        Set<String> serverRoutes = new TreeSet<>();
        Pattern mapping = Pattern.compile("@(Get|Post|Delete|Put|Patch)Mapping\\(\"([^\"]+)\"\\)");
        for (String source : AdministrationApiSourceSupport.sources(Paths.get("src/main/java/com/github/sparkzxl/oauth/administration")).values()) {
            if (!source.contains("@RequestMapping(\"/internal/api/v1\")")) { continue; }
            Matcher mappings = mapping.matcher(source);
            while (mappings.find()) { serverRoutes.add(mappings.group(1).toUpperCase(Locale.ROOT) + " " + mappings.group(2)); }
        }
        assertFalse(serverRoutes.isEmpty());
        assertEquals(serverRoutes, clientRoutes, "versioned API HTTP method/path mismatch");
    }
}
