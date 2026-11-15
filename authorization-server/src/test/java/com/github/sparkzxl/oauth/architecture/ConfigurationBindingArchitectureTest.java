package com.github.sparkzxl.oauth.architecture;

import java.io.IOException;
import java.util.*;
import java.util.regex.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigurationBindingArchitectureTest {
    @Test
    void propertyPrefixesAndDeclaredFieldsStayStable() throws IOException {
        Map<String, String> actual = new TreeMap<>();
        Pattern fields = Pattern.compile("private\\s+(?:final\\s+)?[\\w<>?, .]+\\s+\\w+\\s*(?:=[^;]+)?;");
        for (Map.Entry<String, String> entry : ConsolidationArchitectureSupport.sources().entrySet()) {
            Matcher annotation = Pattern.compile("@ConfigurationProperties\\s*\\([^)]*\\)").matcher(entry.getValue());
            if (!annotation.find()) { continue; }
            assertTrue(entry.getKey().contains(".infrastructure.") || entry.getKey().contains(".bootstrap."), entry.getKey());
            List<String> values = new ArrayList<>();
            values.add(annotation.group().replaceAll("\\s+", " "));
            Matcher field = fields.matcher(entry.getValue());
            while (field.find()) { values.add(field.group().replaceAll("\\s+", " ")); }
            actual.put(entry.getKey(), String.join(" | ", values));
        }
        ConsolidationArchitectureSupport.assertFrozen("configuration.tsv", actual);
    }
}
