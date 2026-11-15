package com.github.sparkzxl.oauth.administration.authentication.application.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 认证分页Schema注册表测试。
 *
 * @author zhouxinlei
 * @since 2026-08-30
 */
class AuthPageSchemaRegistryTest {

    private final AuthPageSchemaRegistry registry = new AuthPageSchemaRegistry();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void defaultsContainWhitelistedB2AndB3Fields() throws IOException {
        JsonNode result = registry.defaults();

        assertThat(result.get("schemaVersion").asText()).isEqualTo("2026-11");
        assertThat(result.fieldNames()).toIterable().containsExactly("schemaVersion", "base", "pages");
        assertThat(result.get("base").fieldNames()).toIterable()
                .containsExactly("displayName", "tokens", "layout", "content", "slots");
        assertThat(result.at("/base/displayName").asText()).isEqualTo("Apollo Identity");
        assertThat(result.at("/base/tokens/primaryColor").asText()).isEqualTo("#2563eb");
        assertThat(result.at("/base/layout/variant").asText()).isEqualTo("CENTERED");
        assertThat(result.at("/base/layout/background/kind").asText()).isEqualTo("PRESET");
        assertThat(result.at("/base/layout/background/preset").asText()).isEqualTo("CALM_BLUE");
        assertThat(result.at("/base/content/zh-CN/login.title").asText()).isEqualTo("统一身份登录");
        assertThat(result.at("/base/content/en-US/login.title").asText()).isEqualTo("Sign in");
        assertThat(result.at("/base/tokens/radius").asText()).isEqualTo("MEDIUM");
    }

    @Test
    void capabilitySchemaPublishesTheSameStrictWhitelist() {
        JsonNode schema = registry.schema();

        assertThat(schema.path("$schema").asText()).isEqualTo("https://json-schema.org/draft/2020-12/schema");
        assertThat(schema.path("additionalProperties").asBoolean()).isFalse();
        assertThat(schema.at("/properties/schemaVersion/const").asText()).isEqualTo("2026-11");
        assertThat(schema.at("/properties/base/additionalProperties").asBoolean()).isFalse();
        assertThat(schema.at("/properties/base/properties/tokens/additionalProperties").asBoolean()).isFalse();
        assertThat(schema.at("/properties/base/properties/tokens/properties/primaryColor/pattern").asText())
                .isEqualTo("^#[0-9a-fA-F]{6}$");
        assertThat(schema.at("/properties/base/properties/displayName/pattern").asText())
                .isEqualTo("^[^<>\\u0000-\\u001F]+$");
        assertThat(schema.at("/properties/base/properties/layout/properties/variant/enum").toString())
                .contains("CENTERED", "SPLIT", "MINIMAL", "COMPACT", "SHOWCASE", "PORTAL_FORM");
        assertThat(schema.at("/properties/base/properties/layout/properties/background/properties/preset/enum").toString())
                .contains("CALM_BLUE", "AURORA", "GRAPHITE", "SUNRISE", "MIDNIGHT", "PORTAL_BLUE");
        assertThat(schema.at("/properties/base/properties/layout/properties/background/properties/kind/enum").toString())
                .contains("PRESET", "ASSET");
        assertThat(schema.at("/properties/base/properties/content/properties/zh-CN/properties/footer.copyright").isMissingNode())
                .isFalse();
    }

    @Test
    void normalizesPartialConfigurationAndLowercasesColor() throws IOException {
        JsonNode result = registry.validateAndNormalize(json("{"
                + "\"schemaVersion\":\"2026-09\","
                + "\"base\":{"
                + "\"displayName\":\"Data Gateway\","
                + "\"tokens\":{\"primaryColor\":\"#1D4ED8\"},"
                + "\"layout\":{\"variant\":\"SPLIT\",\"background\":{\"preset\":\"GRAPHITE\"}},"
                + "\"content\":{\"zh-CN\":{\"login.title\":\"Data Gateway 登录\"}}"
                + "}}"));

        assertThat(result.at("/base/displayName").asText()).isEqualTo("Data Gateway");
        assertThat(result.at("/base/tokens/primaryColor").asText()).isEqualTo("#1d4ed8");
        assertThat(result.at("/base/layout/variant").asText()).isEqualTo("SPLIT");
        assertThat(result.at("/base/layout/background/preset").asText()).isEqualTo("GRAPHITE");
        assertThat(result.at("/base/content/zh-CN/login.description").asText()).isNotEmpty();
    }

    @Test
    void normalizesAssetBackgroundAndPageOverrides() throws IOException {
        JsonNode result = registry.validateAndNormalize(json("{"
                + "\"schemaVersion\":\"2026-10\","
                + "\"base\":{\"layout\":{\"background\":{\"kind\":\"ASSET\",\"assetId\":9}}},"
                + "\"pages\":{\"consent\":{\"tokens\":{\"radius\":\"SMALL\"},"
                + "\"slots\":{\"preForm\":[{\"component\":\"SECURITY_NOTICE\",\"variant\":\"STANDARD\"}]}}}"
                + "}"));

        assertThat(result.at("/base/layout/background/kind").asText()).isEqualTo("ASSET");
        assertThat(result.at("/base/layout/background/assetId").asLong()).isEqualTo(9);
        assertThat(result.at("/pages/consent/tokens/radius").asText()).isEqualTo("SMALL");
        assertThat(result.at("/pages/consent/slots/preForm/0/component").asText()).isEqualTo("SECURITY_NOTICE");
    }

    @Test
    void acceptsEverySupportedSchemaVersionAndNormalizesItToTheCurrentOne() throws IOException {
        for (String version : new String[]{"2026-09", "2026-10", "2026-11"}) {
            JsonNode result = registry.validateAndNormalize(json("{\"schemaVersion\":\"" + version + "\"}"));

            assertThat(result.get("schemaVersion").asText()).isEqualTo("2026-11");
        }
        assertThat(registry.layouts()).containsExactly("CENTERED", "SPLIT", "MINIMAL", "COMPACT", "SHOWCASE", "PORTAL_FORM");
        assertThat(registry.backgrounds())
                .containsExactly("CALM_BLUE", "AURORA", "GRAPHITE", "SUNRISE", "MIDNIGHT", "PORTAL_BLUE");
        assertThat(registry.defaults().at("/base/layout/variant").asText()).isEqualTo("CENTERED");
        assertThat(registry.defaults().at("/base/layout/background/preset").asText()).isEqualTo("CALM_BLUE");
    }

    @Test
    void normalizesPortalFormLayoutAndBackground() throws IOException {
        JsonNode result = registry.validateAndNormalize(json("{"
                + "\"schemaVersion\":\"2026-10\","
                + "\"base\":{\"layout\":{\"variant\":\"PORTAL_FORM\",\"background\":{\"preset\":\"PORTAL_BLUE\"}},"
                + "\"slots\":{\"preForm\":[{\"component\":\"SECURITY_NOTICE\",\"variant\":\"STANDARD\"}]},"
                + "\"content\":{\"zh-CN\":{\"login.title\":\"门户登录\"}}},"
                + "\"pages\":{\"login\":{\"layout\":{\"variant\":\"PORTAL_FORM\"}}}}"));

        assertThat(result.at("/base/layout/variant").asText()).isEqualTo("PORTAL_FORM");
        assertThat(result.at("/base/layout/background/preset").asText()).isEqualTo("PORTAL_BLUE");
        assertThat(result.at("/base/slots/preForm/0/component").asText()).isEqualTo("SECURITY_NOTICE");
        assertThat(result.at("/base/slots/aside").isMissingNode()).isTrue();
        assertThat(result.at("/pages/login/layout/variant").asText()).isEqualTo("PORTAL_FORM");
    }

    @Test
    void rejectsAsideConfigurationForPortalFormLayout() {
        assertThatThrownBy(() -> registry.validateAndNormalize(json("{"
                + "\"schemaVersion\":\"2026-11\","
                + "\"base\":{\"layout\":{\"variant\":\"PORTAL_FORM\"},"
                + "\"slots\":{\"aside\":[{\"component\":\"BRAND_INTRO\",\"variant\":\"STATEMENT\"}]}}}")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("base.slots.aside")
                .hasMessageContaining("PORTAL_FORM");
        assertThatThrownBy(() -> registry.validateAndNormalize(json("{"
                + "\"schemaVersion\":\"2026-11\","
                + "\"base\":{\"layout\":{\"variant\":\"SPLIT\"}},"
                + "\"pages\":{\"register\":{\"layout\":{\"variant\":\"PORTAL_FORM\"},"
                + "\"slots\":{\"aside\":[{\"component\":\"BRAND_INTRO\",\"variant\":\"STATEMENT\"}]}}}}")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("pages.register.slots.aside")
                .hasMessageContaining("PORTAL_FORM");
    }

    @Test
    void rejectsInheritedBaseAsideWhenAPageResolvesToPortalForm() {
        assertThatThrownBy(() -> registry.validateAndNormalize(json("{"
                + "\"schemaVersion\":\"2026-11\","
                + "\"base\":{\"layout\":{\"variant\":\"SPLIT\"},"
                + "\"slots\":{\"aside\":[{\"component\":\"BRAND_INTRO\",\"variant\":\"STATEMENT\"}]}},"
                + "\"pages\":{\"login\":{\"layout\":{\"variant\":\"PORTAL_FORM\"}}}}")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("pages.login.slots.aside");
    }

    @Test
    void rejectsUnknownFieldsAtEverySchemaLevel() {
        assertThatThrownBy(() -> registry.validateAndNormalize(json("{\"schemaVersion\":\"2026-09\",\"renderer\":\"EXTERNAL_PAGE\"}")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("未知字段");
        assertThatThrownBy(() -> registry.validateAndNormalize(json(
                "{\"schemaVersion\":\"2026-09\",\"base\":{\"scripts\":[]}}")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("未知字段");
        assertThatThrownBy(() -> registry.validateAndNormalize(json(
                "{\"schemaVersion\":\"2026-09\",\"base\":{\"tokens\":{\"secondaryColor\":\"#123456\"}}}")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("未知字段");
        assertThatThrownBy(() -> registry.validateAndNormalize(json(
                "{\"schemaVersion\":\"2026-09\",\"base\":{\"layout\":{\"background\":{\"assetUrl\":\"https://evil.test\"}}}}}")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("未知字段");
    }

    @Test
    void rejectsMarkupScriptsAndUnsupportedSchemaVersion() {
        assertThatThrownBy(() -> registry.validateAndNormalize(json(
                "{\"schemaVersion\":\"2026-08\"}")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Schema 版本不受支持");
        assertThatThrownBy(() -> registry.validateAndNormalize(json(
                "{\"schemaVersion\":\"2026-09\",\"base\":{\"displayName\":\"<script>alert(1)</script>\"}}")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("displayName 内容非法");
        assertThatThrownBy(() -> registry.validateAndNormalize(json(
                "{\"schemaVersion\":\"2026-09\",\"base\":{\"tokens\":{\"primaryColor\":\"javascript:alert(1)\"}}}")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("primaryColor 内容非法");
        assertThatThrownBy(() -> registry.validateAndNormalize(json(
                "{\"schemaVersion\":\"2026-09\",\"base\":{\"tokens\":{\"primaryColor\":\"#12345g\"}}}")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("primaryColor 必须是 #RRGGBB HEX 颜色");
        assertThatThrownBy(() -> registry.validateAndNormalize(json(
                "{\"schemaVersion\":\"2026-09\",\"base\":{\"layout\":{\"variant\":\"CUSTOM\"}}}")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("variant 取值不受支持");
        assertThatThrownBy(() -> registry.validateAndNormalize(json(
                "{\"schemaVersion\":\"2026-10\",\"base\":{\"layout\":{\"background\":{\"kind\":\"ASSET\"}}}}}")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("background.assetId 必须是正整数");
    }

    @Test
    void rejectsInaccessibleColorAndOverlongText() {
        assertThatThrownBy(() -> registry.validateAndNormalize(json(
                "{\"schemaVersion\":\"2026-09\",\"base\":{\"tokens\":{\"primaryColor\":\"#f5f5f5\"}}}")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("对比度不足");
        assertThatThrownBy(() -> registry.validateAndNormalize(json(
                "{\"schemaVersion\":\"2026-09\",\"base\":{\"content\":{\"zh-CN\":{\"login.title\":"
                        + "\"123456789012345678901234567890123456789012345678901234567890123\"}}}}}")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("login.title 内容非法");
    }

    private JsonNode json(String value) throws IOException {
        return objectMapper.readTree(value);
    }
}
