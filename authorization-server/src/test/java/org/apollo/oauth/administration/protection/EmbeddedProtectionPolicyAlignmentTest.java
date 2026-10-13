package org.apollo.oauth.administration.protection;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import org.apollo.oauth.administration.protection.domain.model.DynamicProtectedAttributeCatalog;
import org.apollo.protection.embedded.policy.FilePolicySource;
import org.apollo.protection.embedded.policy.ProtectionPolicyDocument;
import org.apollo.protection.sdk.descriptor.ProtectionDescriptor;
import org.apollo.protection.sdk.descriptor.config.JsonProtectionDescriptorLoader;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * EmbeddedProtection策略Alignment测试。
 *
 * @author zhouxinlei
 * @since 2026-09-27
 */
class EmbeddedProtectionPolicyAlignmentTest {

    @Test
    void classpathPolicyMatchesVersionNInventoryAndProviderPairs() {
        ProtectionPolicyDocument policy = new FilePolicySource(new DefaultResourceLoader(),
                "classpath:protection/protection-policy.json", null, false).load();

        assertThat(policy.getSchemaVersion()).isEqualTo(1);
        assertThat(policy.getApplicationId()).isEqualTo("apollo-user-center");
        assertThat(policy.getProviders()).hasSize(2);
        assertThat(policy.getKeyVersions()).hasSize(1);
        assertThat(policy.getProfiles()).hasSize(4);
        assertThat(policy.getValidationRules()).hasSize(4);
        assertThat(policy.getBindings()).hasSize(50);

        assertThat(policy.getProfiles())
                .allSatisfy(profile -> {
                    assertThat(profile.getEncryptProviderId()).isEqualTo("gm-sm4-envelope");
                    assertThat(profile.getIndexProviderId()).isEqualTo("hmac-sm3");
                    assertThat(profile.getAlgorithmId()).isEqualTo(1);
                    assertThat(profile.getKeyVersion()).isEqualTo(1);
                });
    }

    @Test
    void descriptorsExactlyMatchWriteBindings() {
        ProtectionPolicyDocument policy = new FilePolicySource(new DefaultResourceLoader(),
                "classpath:protection/protection-policy.json", null, false).load();
        JsonProtectionDescriptorLoader staticLoader = new JsonProtectionDescriptorLoader();
        DynamicProtectedAttributeCatalog dynamicCatalog =
                DynamicProtectedAttributeCatalog.fromResource(staticLoader);

        Set<String> descriptorIdentities = new LinkedHashSet<>();
        for (ProtectionDescriptor descriptor : staticLoader.load()) {
            descriptorIdentities.add(descriptor.getEntityName() + ':' + descriptor.getFieldName()
                    + ':' + descriptor.getPurpose());
        }
        for (ProtectionDescriptor descriptor : dynamicCatalog.load()) {
            descriptorIdentities.add(descriptor.getEntityName() + ':' + descriptor.getFieldName()
                    + ':' + descriptor.getPurpose());
        }

        Set<String> writeBindingIdentities = new HashSet<>();
        policy.getBindings().forEach(binding -> {
            if (binding.getAllowedOperations() != null
                    && binding.getAllowedOperations().contains("PROTECT")) {
                writeBindingIdentities.add(binding.getEntityName() + ':' + binding.getFieldName()
                        + ':' + binding.getPurpose());
            }
        });

        assertThat(descriptorIdentities).hasSize(13);
        assertThat(writeBindingIdentities).hasSize(13);
        assertThat(descriptorIdentities).isEqualTo(writeBindingIdentities);
    }
}
