package org.apollo.oauth.administration.protection.infrastructure.adapter;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 组织属性Legacy值解析器测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class OrganizationAttributeLegacyValueResolverTest {

    @Test
    void acceptsOnlyValuesMatchingTheRegisteredFieldFormat() {
        assertThat(OrganizationAttributeLegacyValueResolver.classify(
                "ORGANIZATION_BENEFICIARY_ACCOUNT_NUMBER", "6222021234567890", "PLAINTEXT"))
                .isEqualTo(OrganizationAttributeLegacyValueResolver.Kind.PLAINTEXT);
        assertThat(OrganizationAttributeLegacyValueResolver.classify(
                "ORGANIZATION_BENEFICIARY_OPENING_BANK_NUMBER", "123456789012", "PLAINTEXT"))
                .isEqualTo(OrganizationAttributeLegacyValueResolver.Kind.PLAINTEXT);
        assertThat(OrganizationAttributeLegacyValueResolver.classify(
                "ORGANIZATION_CONTACT_PHONE", "13800000000", "PLAINTEXT"))
                .isEqualTo(OrganizationAttributeLegacyValueResolver.Kind.PLAINTEXT);
        assertThat(OrganizationAttributeLegacyValueResolver.classify(
                "ORGANIZATION_ID_NUMBER", "110101199001011234", "PLAINTEXT"))
                .isEqualTo(OrganizationAttributeLegacyValueResolver.Kind.PLAINTEXT);
    }

    @Test
    void rejectsBlankMaskedAndInvalidValues() {
        assertThat(OrganizationAttributeLegacyValueResolver.classify(
                "ORGANIZATION_ID_NUMBER", "", "PLAINTEXT"))
                .isEqualTo(OrganizationAttributeLegacyValueResolver.Kind.UNKNOWN);
        assertThat(OrganizationAttributeLegacyValueResolver.classify(
                "ORGANIZATION_CONTACT_PHONE", "138****0000", "PLAINTEXT"))
                .isEqualTo(OrganizationAttributeLegacyValueResolver.Kind.UNKNOWN);
        assertThat(OrganizationAttributeLegacyValueResolver.classify(
                "ORGANIZATION_BENEFICIARY_ACCOUNT_NUMBER", "保函受益人账户号", "PLAINTEXT"))
                .isEqualTo(OrganizationAttributeLegacyValueResolver.Kind.UNKNOWN);
        assertThat(OrganizationAttributeLegacyValueResolver.classify(
                "ORGANIZATION_BENEFICIARY_ACCOUNT_NUMBER", "2222", "PLAINTEXT"))
                .isEqualTo(OrganizationAttributeLegacyValueResolver.Kind.UNKNOWN);
        assertThat(OrganizationAttributeLegacyValueResolver.classify(
                "ORGANIZATION_BENEFICIARY_OPENING_BANK_NUMBER", "1", "PLAINTEXT"))
                .isEqualTo(OrganizationAttributeLegacyValueResolver.Kind.UNKNOWN);
    }
}
