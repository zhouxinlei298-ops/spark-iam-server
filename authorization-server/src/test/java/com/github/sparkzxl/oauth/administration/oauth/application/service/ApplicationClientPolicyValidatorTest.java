package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.core.support.ArgumentException;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientPolicy;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 应用客户端策略校验器测试。
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
class ApplicationClientPolicyValidatorTest {

    private final ApplicationClientPolicyValidator validator = new ApplicationClientPolicyValidator(new ObjectMapper());

    @Test
    void acceptsAValidPublicJwkSetAndOidcPolicy() {
        ApplicationClientPolicy policy = new ApplicationClientPolicy()
                .setIdTokenSignedResponseAlg("ES256")
                .setTokenEndpointAuthMethod("client_secret_post")
                .setSubjectType("public")
                .setJwks("{\"keys\":[{\"kty\":\"EC\",\"crv\":\"P-256\",\"x\":\"x\",\"y\":\"y\"}]}")
                .setDefaultMaxAgeSeconds(300)
                .setDefaultAcrValues("urn:spark-iam:acr:mfa");

        assertDoesNotThrow(() -> validator.validate(policy));
    }

    @Test
    void rejectsPrivateJwkMaterial() {
        ApplicationClientPolicy policy = new ApplicationClientPolicy()
                .setJwks("{\"keys\":[{\"kty\":\"RSA\",\"n\":\"n\",\"e\":\"AQAB\",\"d\":\"private\"}]}");

        assertThrows(ArgumentException.class, () -> validator.validate(policy));
    }

    @Test
    void rejectsLocalOrInsecureJwksUris() {
        assertThrows(ArgumentException.class,
                () -> validator.validate(new ApplicationClientPolicy().setJwksUri("http://keys.example.com/jwks")));
        assertThrows(ArgumentException.class,
                () -> validator.validate(new ApplicationClientPolicy().setJwksUri("https://127.0.0.1/jwks")));
    }

    @Test
    void rejectsUnsupportedAlgorithmsAndInvalidMaxAge() {
        assertThrows(ArgumentException.class,
                () -> validator.validate(new ApplicationClientPolicy().setIdTokenSignedResponseAlg("HS256")));
        assertThrows(ArgumentException.class,
                () -> validator.validate(new ApplicationClientPolicy().setIdTokenSignedResponseAlg("RS384")));
        assertThrows(ArgumentException.class,
                () -> validator.validate(new ApplicationClientPolicy().setDefaultMaxAgeSeconds(0)));
    }

    @Test
    void requiresSectorIdentifierForPairwiseSubjects() {
        assertThrows(ArgumentException.class,
                () -> validator.validate(new ApplicationClientPolicy().setSubjectType("pairwise")));
    }

    @Test
    void acceptsPrivateKeyJwtWithPublishedPublicKeys() {
        assertDoesNotThrow(() -> validator.validate(new ApplicationClientPolicy()
                .setTokenEndpointAuthMethod("private_key_jwt")
                .setJwks("{\"keys\":[{\"kty\":\"RSA\",\"n\":\"n\",\"e\":\"AQAB\"}]}")));
    }

    @Test
    void rejectsPrivateKeyJwtWithoutPublishedPublicKeys() {
        assertThrows(ArgumentException.class, () -> validator.validate(new ApplicationClientPolicy()
                .setTokenEndpointAuthMethod("private_key_jwt")));
    }

    @Test
    void rejectsJwksUriThatResolvesToALoopbackAddress() {
        // localhost 在 DNS 解析前的 URI 形态校验阶段即被拦截
        assertThrows(ArgumentException.class,
                () -> validator.validate(new ApplicationClientPolicy().setJwksUri("https://localhost/jwks")));
        // 解析到保留/私有地址的主机名会被 DNS 预检查拒绝
        assertThrows(ArgumentException.class,
                () -> validator.validate(new ApplicationClientPolicy().setJwksUri("https://127.0.0.1/jwks")));
    }

    @Test
    void requiresRegisteredAcrLevelForClientMinimumAcr() {
        // 已登记等级可用
        assertDoesNotThrow(() -> validator.validate(new ApplicationClientPolicy()
                .setMinimumAcrValue("urn:spark-iam:acr:mfa")));
        assertDoesNotThrow(() -> validator.validate(new ApplicationClientPolicy()
                .setMinimumAcrValue("urn:spark-iam:acr:mfa-strong")));
        // 历史别名与未知 URN 不得作为最低等级（不兼容旧 ACR/LoA）
        assertThrows(ArgumentException.class, () -> validator.validate(new ApplicationClientPolicy()
                .setMinimumAcrValue("urn:spark-iam:acr:pwd-otp")));
        assertThrows(ArgumentException.class, () -> validator.validate(new ApplicationClientPolicy()
                .setMinimumAcrValue("urn:high")));
    }

    @Test
    void acceptsMappedCustomUrnAsClientMinimumAcr() {
        ApplicationClientPolicy policy = new ApplicationClientPolicy()
                .setAcrLoaMap("{\"urn:example:acr:hardware\":40}")
                .setMinimumAcrValue("urn:example:acr:hardware");

        assertDoesNotThrow(() -> validator.validate(policy));
    }

    @Test
    void rejectsMinimumAcrNotRegisteredInMapping() {
        // 未登记的自定义 URN 在协议侧按"无法证明"处理，发布期必须拦下
        assertThrows(ArgumentException.class, () -> validator.validate(new ApplicationClientPolicy()
                .setAcrLoaMap("{\"urn:example:acr:hardware\":40}")
                .setMinimumAcrValue("urn:example:acr:other")));
    }

    @Test
    void rejectsMalformedAcrLoaMap() {
        // 非 JSON 文本在解析阶段直接失败
        assertThrows(IllegalArgumentException.class, () -> validator.validate(new ApplicationClientPolicy()
                .setAcrLoaMap("not-json")));
        assertThrows(ArgumentException.class, () -> validator.validate(new ApplicationClientPolicy()
                .setAcrLoaMap("[]")));
        assertThrows(ArgumentException.class, () -> validator.validate(new ApplicationClientPolicy()
                .setAcrLoaMap("{}")));
        // 键必须是合法 URN 形状
        assertThrows(ArgumentException.class, () -> validator.validate(new ApplicationClientPolicy()
                .setAcrLoaMap("{\"urn bad\":40}")));
        // 秩必须是 0-100 的整数
        assertThrows(ArgumentException.class, () -> validator.validate(new ApplicationClientPolicy()
                .setAcrLoaMap("{\"urn:example:acr:hardware\":-1}")));
        assertThrows(ArgumentException.class, () -> validator.validate(new ApplicationClientPolicy()
                .setAcrLoaMap("{\"urn:example:acr:hardware\":101}")));
        assertThrows(ArgumentException.class, () -> validator.validate(new ApplicationClientPolicy()
                .setAcrLoaMap("{\"urn:example:acr:hardware\":\"40\"}")));
    }

    @Test
    void rejectsAcrLoaMapBeyondEntryLimit() {
        StringBuilder map = new StringBuilder("{");
        for (int index = 0; index < 65; index++) {
            if (index > 0) {
                map.append(',');
            }
            map.append("\"urn:example:acr:level-").append(index).append("\":").append(index);
        }
        map.append('}');

        assertThrows(ArgumentException.class, () -> validator.validate(new ApplicationClientPolicy()
                .setAcrLoaMap(map.toString())));
    }
}
