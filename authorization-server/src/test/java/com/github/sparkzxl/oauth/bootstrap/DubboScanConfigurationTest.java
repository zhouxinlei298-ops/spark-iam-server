package com.github.sparkzxl.oauth.bootstrap;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * DubboScan配置测试。
 *
 * @author zhouxinlei
 * @since 2026-08-24
 */
class DubboScanConfigurationTest {

    @Test
    void scansTheServerSideAdministrationPackage() throws IOException {
        try (InputStream input = getClass().getClassLoader().getResourceAsStream("bootstrap.yml")) {
            assertNotNull(input, "bootstrap.yml must be available on the test classpath");
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int read;
            while ((read = input.read(buffer)) != -1) {
                output.write(buffer, 0, read);
            }
            String configuration = new String(output.toByteArray(), StandardCharsets.UTF_8);

            assertTrue(configuration.contains("base-packages: com.github.sparkzxl.oauth.administration"));
            assertFalse(configuration.contains("base-packages: com.github.sparkzxl.integration.admin.dubbo"),
                    "Dubbo scanning must not target client-side @DubboReference proxies");
        }
    }
}
