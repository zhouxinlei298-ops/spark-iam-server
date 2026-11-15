package com.github.sparkzxl.oauth.architecture;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * 远端仓库可清空重发布，因此 SDK 包结构重排不通过版本号表达断裂。
 */
class AdministrationSdkVersionArchitectureTest {
    private static final String INITIAL_VERSION = "1.0.0-SNAPSHOT";

    @Test
    void publishedSdkArtifactsKeepInitialCoordinates() throws Exception {
        Path root = Paths.get("..");
        assertEquals(INITIAL_VERSION, projectVersion(root.resolve("integrations/administration-api/pom.xml")));
        assertEquals(INITIAL_VERSION, projectVersion(root.resolve("integrations/administration-client-http/pom.xml")));
        assertEquals(INITIAL_VERSION, projectVersion(root.resolve("integrations/administration-client-dubbo/pom.xml")));
        assertEquals(INITIAL_VERSION, projectVersion(root.resolve("integrations/administration-spring-boot-starter/pom.xml")));
        String parent = new String(Files.readAllBytes(root.resolve("pom.xml")), StandardCharsets.UTF_8);
        assertFalse(parent.contains("1.1.0-SNAPSHOT"));
    }

    private String projectVersion(Path pom) throws Exception {
        Document document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(pom.toFile());
        Element project = document.getDocumentElement();
        assertEquals("project", project.getNodeName());
        Element version = (Element) project.getElementsByTagName("version").item(0);
        if (version == null) {
            throw new AssertionError("missing project version in " + pom);
        }
        return version.getTextContent().trim();
    }
}
