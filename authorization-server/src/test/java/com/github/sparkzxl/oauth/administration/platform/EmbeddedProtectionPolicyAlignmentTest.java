package com.github.sparkzxl.oauth.administration.platform;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import com.github.sparkzxl.protection.embedded.policy.FilePolicySource;
import com.github.sparkzxl.protection.embedded.policy.ProtectionPolicyDocument;
import com.github.sparkzxl.protection.sdk.descriptor.ProtectionDescriptor;
import com.github.sparkzxl.protection.sdk.descriptor.config.JsonProtectionDescriptorLoader;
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
        assertThat(policy.getApplicationId()).isEqualTo("spark-iam-server");
        assertThat(policy.getProviders()).hasSize(2);
        assertThat(policy.getKeyVersions()).hasSize(1);
        assertThat(policy.getProfiles()).hasSize(4);
        assertThat(policy.getValidationRules()).hasSize(4);
        assertThat(policy.getBindings()).hasSize(39);
        assertThat(policy.getBindings())
                .filteredOn(binding -> "PROTECTION_BULK_DECRYPT".equals(binding.getPurpose()))
                .hasSize(8);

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

        Set<String> descriptorIdentities = new LinkedHashSet<>();
        for (ProtectionDescriptor descriptor : staticLoader.load()) {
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

        assertThat(descriptorIdentities).hasSize(8);
        assertThat(writeBindingIdentities).hasSize(8);
        assertThat(descriptorIdentities).isEqualTo(writeBindingIdentities);
    }
}
