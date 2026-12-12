package com.github.sparkzxl.oauth.administration.oauth.domain.model;

import com.github.sparkzxl.oauth.administration.oauth.application.service.ApplicationProvisioningPolicy;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientSecret;
import com.github.sparkzxl.oauth.administration.shared.contract.application.AppTypeEnum;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 客户端密钥哈希格式回归：展示镜像的门控与存量哈希行、创建播种、轮换签发必须逐字节同格式，
 * 否则所有已登记客户端都会认证失败，或读时门控把有效密钥误判为不可展示。
 *
 * @author zhouxinlei
 * @since 2026-12-09
 */
class ClientSecretHashesTest {

    @Test
    void keepsTheLegacySha256PrefixAndLowercaseHexFormat() {
        // SHA-256("abc") 的标准摘要，锁定格式不随实现改写而漂移。
        assertThat(ClientSecretHashes.sha256("abc"))
                .isEqualTo("{sha256}ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad")
                .hasSize(72);
        assertThat(ClientSecretHashes.sha256("ABC")).isNotEqualTo(ClientSecretHashes.sha256("abc"));
    }

    @Test
    void matchesOnlyWhenThePlaintextProducesTheStoredHash() {
        String stored = ClientSecretHashes.sha256("secret-A");

        assertThat(ClientSecretHashes.matches("secret-A", stored)).isTrue();
        assertThat(ClientSecretHashes.matches("secret-B", stored)).isFalse();
        assertThat(ClientSecretHashes.matches(null, stored)).isFalse();
        assertThat(ClientSecretHashes.matches("secret-A", null)).isFalse();
        assertThat(ClientSecretHashes.matches("secret-A", "")).isFalse();
    }

    @Test
    void provisioningSeedsTheSameFormatThatRotationIssues() {
        // 创建时播种的哈希行必须与轮换签发同格式：读时门控与认证共用这一份哈希。
        ApplicationProvisioningPolicy policy = new ApplicationProvisioningPolicy(null, null, null);
        Application application = new Application().setAppId("server-app").setTenantId("tenant-a")
                .setAppType(AppTypeEnum.SERVER.getCode()).setAppSecret("seeded-secret");

        ApplicationClientSecret seeded = policy.defaultClientSecret(application);

        assertThat(seeded.getSecretHash()).isEqualTo(ClientSecretHashes.sha256("seeded-secret"));
        assertThat(ClientSecretHashes.matches("seeded-secret", seeded.getSecretHash())).isTrue();
    }
}
