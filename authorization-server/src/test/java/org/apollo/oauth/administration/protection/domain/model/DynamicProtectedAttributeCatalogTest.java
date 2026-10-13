package org.apollo.oauth.administration.protection.domain.model;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;
import java.util.Collections;
import org.apollo.oauth.administration.protection.infrastructure.config.DynamicProtectedAttributeCatalogConfiguration;
import org.apollo.protection.sdk.descriptor.ProtectionDescriptor;
import org.apollo.protection.sdk.descriptor.config.JsonProtectionDescriptorLoader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

/**
 * Dynamic保护属性Catalog测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DynamicProtectedAttributeCatalogTest {

    @Mock
    private JsonProtectionDescriptorLoader staticLoader;

    @Test
    void parsesCatalogAndExposesOnlyGenericDescriptors() {
        DynamicProtectedAttributeCatalog catalog = catalog(configuration());

        assertThat(catalog.load()).hasSize(1);
        ProtectionDescriptor descriptor = catalog.load().iterator().next();
        assertThat(descriptor.getOwnerType()).isEqualTo("ORGANIZATION");
        assertThat(descriptor.getFieldCode()).isEqualTo("ORGANIZATION_CONTACT_PHONE");
        assertThat(descriptor.getIndexType()).isEqualTo("EXACT");
        assertThat(catalog.findByPhysicalCode("ORGANIZATION", "contactPhone")).isNotNull();
        assertThat(catalog.findByProtectionCode("ORGANIZATION",
                "ORGANIZATION_CONTACT_PHONE")).isNotNull();
    }

    @Test
    void shipsExactlyThreeOrganizationAttributes() throws Exception {
        try (InputStream stream = Thread.currentThread().getContextClassLoader()
                .getResourceAsStream("protection/dynamic-protected-attributes.json")) {
            JSONObject configuration = JSON.parseObject(stream, null);
            assertThat(configuration.getJSONArray("attributes"))
                    .extracting(attribute -> ((JSONObject) attribute).getString("physicalFieldCode"))
                    .containsExactly("contactPhone", "beneficiaryAccountNumber",
                            "beneficiaryOpeningBankNumber");
        }
    }

    @Test
    void springConfigurationCreatesCatalogFromShippedResource() {
        when(staticLoader.load()).thenReturn(Collections.emptyList());

        new ApplicationContextRunner()
                .withBean(JsonProtectionDescriptorLoader.class, () -> staticLoader)
                .withUserConfiguration(DynamicProtectedAttributeCatalogConfiguration.class)
                .run(context -> {
                    assertThat(context).hasSingleBean(DynamicProtectedAttributeCatalog.class);
                    assertThat(context.getBean(DynamicProtectedAttributeCatalog.class).load()).hasSize(3);
                });
    }

    @Test
    void catalogDeclaresExactlyOnePrivateConstructor() {
        Constructor<?>[] constructors = DynamicProtectedAttributeCatalog.class.getDeclaredConstructors();

        assertThat(constructors).hasSize(1);
        assertThat(Modifier.isPrivate(constructors[0].getModifiers())).isTrue();
    }

    @Test
    void catalogDoesNotRequireTenantTemplateConfiguration() {
        when(staticLoader.load()).thenReturn(Collections.emptyList());

        DynamicProtectedAttributeCatalog catalog = DynamicProtectedAttributeCatalog.fromConfiguration(
                configuration(), staticLoader);

        assertThat(catalog.findByPhysicalCode("ORGANIZATION", "contactPhone")).isNotNull();
    }

    @Test
    void rejectsUnknownAttributeField() {
        JSONObject configuration = configuration();
        configuration.getJSONArray("attributes").getJSONObject(0).put("tableName", "sys_organization_attribute");

        assertThatThrownBy(() -> catalog(configuration))
                .isInstanceOf(DynamicProtectedAttributeCatalogException.class)
                .hasMessage("dynamic attribute contains unknown fields");
    }

    @Test
    void rejectsMissingJsonAtStartup() {
        assertThatThrownBy(() -> DynamicProtectedAttributeCatalog.fromResource(
                "protection/dynamic-protected-attributes-missing.json", staticLoader))
                .isInstanceOf(DynamicProtectedAttributeCatalogException.class)
                .hasMessage("dynamic protected attribute json not found");
    }

    @Test
    void rejectsMalformedJsonAtStartup() {
        assertThatThrownBy(() -> DynamicProtectedAttributeCatalog.fromResource(
                "protection/invalid-dynamic-protected-attributes.json", staticLoader))
                .isInstanceOf(DynamicProtectedAttributeCatalogException.class)
                .hasMessage("dynamic protected attribute json is invalid");
    }

    @Test
    void rejectsDuplicatePhysicalFieldCode() {
        JSONObject configuration = configuration();
        configuration.getJSONArray("attributes").add(attribute());

        assertThatThrownBy(() -> catalog(configuration))
                .isInstanceOf(DynamicProtectedAttributeCatalogException.class)
                .hasMessage("duplicate dynamic physical field code");
    }

    @Test
    void rejectsDuplicateProtectionFieldCodeThroughStaticCatalog() {
        when(staticLoader.load()).thenReturn(Collections.singletonList(new ProtectionDescriptor(
                "organization", "contactPhone", "ORGANIZATION", "ORGANIZATION_CONTACT_PHONE",
                "ORGANIZATION_PROFILE_WRITE", "PHONE", "PHONE", "EXACT")));

        assertThatThrownBy(() -> DynamicProtectedAttributeCatalog.fromConfiguration(
                configuration(), staticLoader))
                .isInstanceOf(DynamicProtectedAttributeCatalogException.class)
                .hasMessage("dynamic descriptor duplicates the static protected field catalog");
    }

    @Test
    void rejectsNonExactIndex() {
        JSONObject configuration = configuration();
        configuration.getJSONArray("attributes").getJSONObject(0).put("indexType", "LIKE");

        assertThatThrownBy(() -> catalog(configuration))
                .isInstanceOf(DynamicProtectedAttributeCatalogException.class)
                .hasMessage("dynamic attribute index type must be EXACT");
    }

    @Test
    void rejectsProtectionFieldCodeLongerThanProjectionColumn() {
        JSONObject configuration = configuration();
        StringBuilder fieldCode = new StringBuilder();
        for (int i = 0; i < 65; i++) {
            fieldCode.append('A');
        }
        configuration.getJSONArray("attributes").getJSONObject(0)
                .put("fieldCode", fieldCode.toString());

        assertThatThrownBy(() -> catalog(configuration))
                .isInstanceOf(DynamicProtectedAttributeCatalogException.class)
                .hasMessage("dynamic protection field code exceeds 64 chars");
    }

    private DynamicProtectedAttributeCatalog catalog(JSONObject configuration) {
        when(staticLoader.load()).thenReturn(Collections.emptyList());
        return DynamicProtectedAttributeCatalog.fromConfiguration(configuration, staticLoader);
    }

    private JSONObject configuration() {
        JSONObject root = new JSONObject();
        root.put("catalogVersion", 1);
        JSONArray attributes = new JSONArray();
        attributes.add(attribute());
        root.put("attributes", attributes);
        return root;
    }

    private JSONObject attribute() {
        JSONObject value = new JSONObject();
        value.put("templateCode", "organization");
        value.put("ownerType", "ORGANIZATION");
        value.put("physicalFieldCode", "contactPhone");
        value.put("entityName", "organization");
        value.put("fieldName", "contactPhone");
        value.put("fieldCode", "ORGANIZATION_CONTACT_PHONE");
        value.put("purpose", "ORGANIZATION_PROFILE_WRITE");
        value.put("normalizer", "PHONE");
        value.put("maskRule", "PHONE");
        value.put("indexType", "EXACT");
        return value;
    }
}
