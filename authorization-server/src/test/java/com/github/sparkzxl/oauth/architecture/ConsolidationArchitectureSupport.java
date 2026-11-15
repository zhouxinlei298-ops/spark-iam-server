package com.github.sparkzxl.oauth.architecture;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.Stream;
import static org.junit.jupiter.api.Assertions.*;

/** Source-level guards include FQCN use and expand wildcard imports against the actual source inventory. */
final class ConsolidationArchitectureSupport {
    static final Path SOURCE = Paths.get("src/main/java");
    static final Path BASELINE = Paths.get("src/test/resources/architecture/domain-consolidation");
    private static final Pattern REFERENCE = Pattern.compile("\\bcom\\.github\\.sparkzxl\\.oauth\\.[\\w.*]+");
    private ConsolidationArchitectureSupport() { }

    static Map<String, String> sources() throws IOException {
        Map<String, String> result = new TreeMap<>();
        try (Stream<Path> paths = Files.walk(SOURCE)) {
            for (Iterator<Path> iterator = paths.filter(p -> p.toString().endsWith(".java")).iterator(); iterator.hasNext();) {
                Path path = iterator.next();
                String name = SOURCE.relativize(path).toString().replace('/', '.').replaceAll("\\.java$", "");
                result.put(name, new String(Files.readAllBytes(path), StandardCharsets.UTF_8));
            }
        }
        return result;
    }

    static Map<String, Integer> references(String source, Set<String> knownTypes) {
        Map<String, Integer> result = new TreeMap<>();
        Matcher matcher = REFERENCE.matcher(source);
        while (matcher.find()) {
            String name = matcher.group();
            if (name.endsWith(".*")) {
                String owner = name.substring(0, name.length() - 2);
                if (knownTypes.contains(owner)) { result.merge(owner, 1, Integer::sum); }
                String prefix = name.substring(0, name.length() - 1);
                for (String type : knownTypes) {
                    String simple = type.substring(type.lastIndexOf('.') + 1);
                    if (type.startsWith(prefix) && !type.substring(prefix.length()).contains(".")
                            && Pattern.compile("\\b" + Pattern.quote(simple) + "\\b").matcher(source).find()) {
                        result.merge(type, 1, Integer::sum);
                    }
                }
            } else {
                while (!knownTypes.contains(name) && name.contains(".")) {
                    name = name.substring(0, name.lastIndexOf('.'));
                }
                if (knownTypes.contains(name)) { result.merge(name, 1, Integer::sum); }
            }
        }
        return result;
    }

    static String[] boundary(String name) {
        String[] parts = name.split("\\.");
        // 0016 改名后包根为 com.github.sparkzxl.oauth.*（比 org.apollo.oauth 多一层），限界上下文下移一位。
        if (parts.length > 7 && ("administration".equals(parts[4]) || "iam".equals(parts[4]))) {
            return new String[]{parts[4], parts[5], parts[6]};
        }
        return null;
    }

    static Map<String, Integer> debt(String rule) throws IOException {
        Map<String, String> sources = sources();
        Map<String, Integer> result = new TreeMap<>();
        for (Map.Entry<String, String> entry : sources.entrySet()) {
            String[] from = boundary(entry.getKey());
            if (from == null) { continue; }
            if ("shared".equals(rule)) {
                if ("shared".equals(from[1]) && (Pattern.compile("@(TableName|Mapper)\\b|extends IService<").matcher(entry.getValue()).find()
                        || entry.getKey().endsWith("Service"))) { result.put(entry.getKey(), 1); }
                continue;
            }
            for (Map.Entry<String, Integer> dependency : references(entry.getValue(), sources.keySet()).entrySet()) {
                String target = dependency.getKey();
                String[] to = boundary(target);
                if (to == null || entry.getKey().equals(target)) { continue; }
                boolean violation = false;
                if ("layer".equals(rule)) {
                    violation = ("domain".equals(from[2]) && Arrays.asList("application", "interfaces", "infrastructure").contains(to[2]))
                            || ("application".equals(from[2]) && Arrays.asList("interfaces", "infrastructure").contains(to[2]))
                            || ("interfaces".equals(from[2]) && "infrastructure".equals(to[2]));
                } else if ("runtime".equals(rule)) {
                    violation = "iam".equals(from[0]) && "administration".equals(to[0])
                            && !target.startsWith("com.github.sparkzxl.oauth.administration.shared.contract.");
                } else if ("persistence".equals(rule)) {
                    violation = !(from[0].equals(to[0]) && from[1].equals(to[1]))
                            && (target.contains(".infrastructure.entity.") || target.contains(".infrastructure.mapper.")
                            || target.contains(".infrastructure.repository.") || target.contains(".domain.repository."));
                }
                if (violation) { result.put(entry.getKey() + " -> " + target, dependency.getValue()); }
            }
        }
        return result;
    }

    static void assertDebt(String rule, int calibratedEdges) throws IOException {
        Map<String, Integer> expected = new TreeMap<>();
        for (String line : Files.readAllLines(BASELINE.resolve(rule + ".tsv"), StandardCharsets.UTF_8)) {
            if (line.startsWith("#") || line.trim().isEmpty()) { continue; }
            String[] fields = line.split("\\t");
            assertTrue(fields.length >= 3 && !fields[2].trim().isEmpty(), "Exemption requires a reason and removal condition");
            assertNull(expected.put(fields[1], Integer.parseInt(fields[0])), "Duplicate baseline entry");
        }
        assertEquals(calibratedEdges, expected.size(), "Review and lower named baseline after paying debt");
        Map<String, Integer> actual = debt(rule);
        assertEquals(expected, actual, "Dependency baseline changed: pay debt and lower the explicit entry; never broaden the pattern");
    }

    static Map<String, String> annotations(String regex) throws IOException {
        Map<String, String> result = new TreeMap<>();
        Pattern pattern = Pattern.compile(regex);
        for (Map.Entry<String, String> entry : sources().entrySet()) {
            Matcher matcher = pattern.matcher(entry.getValue());
            List<String> values = new ArrayList<>();
            while (matcher.find()) { values.add(matcher.group().replaceAll("\\s+", " ")); }
            if (!values.isEmpty()) { result.put(entry.getKey(), String.join(" | ", values)); }
        }
        return result;
    }

    static void assertFrozen(String file, Map<String, String> actual) throws IOException {
        Map<String, String> expected = new TreeMap<>();
        for (String line : Files.readAllLines(BASELINE.resolve(file), StandardCharsets.UTF_8)) {
            if (line.startsWith("#") || line.trim().isEmpty()) { continue; }
            String[] fields = line.split("\\t", 2);
            expected.put(fields[0], fields[1]);
        }
        assertEquals(expected, actual, "Frozen migration contract changed");
    }
}
