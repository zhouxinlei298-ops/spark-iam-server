package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.RSAKey;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * <p>
 * 程序生成签名密钥（source=generated 引导专用）。
 * </p>
 *
 * <p>复用 JDK {@link KeyPairGenerator}，不引入新依赖；RSA 2048+ 或 EC P-256/P-384/P-521。
 * 仅在部署显式配置 {@code bootstrap.source=generated} 且库内无 ACTIVE 时被引导器调用：
 * {@code auto} 永不生成，避免配置失误变成静默换 key。生成私钥只在 private-key-root 持久时有效。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-12-10
 */
public class SigningKeyGenerator {

    private static final DateTimeFormatter KID_TIMESTAMP =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    /**
     * 生成一个私有签名 JWK。
     *
     * @param algorithm JWS 算法（RS256/RS384/RS512/ES256/ES384/ES512）
     * @param keySize   RSA 密钥长度（EC 忽略）
     * @param kidPrefix kid 前缀，最终 kid 为 {@code <kidPrefix>-<yyyyMMddHHmmss>}
     * @return 含私钥材料、use=sig 的 JWK
     * @throws IllegalArgumentException 算法不受支持或 kid 形态非法时抛出
     */
    public JWK generate(String algorithm, int keySize, String kidPrefix) {
        JWSAlgorithm jwsAlgorithm = JWSAlgorithm.parse(requireSupportedAlgorithm(algorithm));
        String keyId = kidPrefix + "-" + LocalDateTime.now().format(KID_TIMESTAMP);
        if (!keyId.matches(SigningKeyMaterialValidator.KEY_ID_PATTERN)) {
            throw new IllegalArgumentException("generated kid is invalid: check bootstrap.generated.kid-prefix");
        }
        if (isRsa(jwsAlgorithm)) {
            return generateRsa(jwsAlgorithm, keySize, keyId);
        }
        return generateEc(jwsAlgorithm, keyId);
    }

    private JWK generateRsa(JWSAlgorithm algorithm, int keySize, String keyId) {
        int effectiveKeySize = Math.max(keySize, 2048);
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(effectiveKeySize);
            KeyPair keyPair = generator.generateKeyPair();
            return new RSAKey.Builder((RSAPublicKey) keyPair.getPublic())
                    .privateKey((RSAPrivateKey) keyPair.getPrivate())
                    .keyID(keyId)
                    .algorithm(algorithm)
                    .keyUse(KeyUse.SIGNATURE)
                    .build();
        } catch (java.security.NoSuchAlgorithmException exception) {
            throw new IllegalStateException("RSA key generator is unavailable", exception);
        }
    }

    private JWK generateEc(JWSAlgorithm algorithm, String keyId) {
        String curve = curveFor(algorithm);
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
            generator.initialize(new ECGenParameterSpec(curve));
            KeyPair keyPair = generator.generateKeyPair();
            Curve curveParam = curveParamFor(algorithm);
        return new ECKey.Builder(curveParam, (ECPublicKey) keyPair.getPublic())
                    .privateKey((ECPrivateKey) keyPair.getPrivate())
                    .keyID(keyId)
                    .keyUse(KeyUse.SIGNATURE)
                    .build();
        } catch (java.security.NoSuchAlgorithmException | java.security.InvalidAlgorithmParameterException exception) {
            throw new IllegalStateException("EC key generator is unavailable", exception);
        }
    }

    private boolean isRsa(JWSAlgorithm algorithm) {
        return SigningKeyMaterialValidator.isSupportedAlgorithm("RSA", algorithm.getName());
    }

    private String curveFor(JWSAlgorithm algorithm) {
        if (JWSAlgorithm.ES256.equals(algorithm)) {
            return "secp256r1";
        }
        if (JWSAlgorithm.ES384.equals(algorithm)) {
            return "secp384r1";
        }
        return "secp521r1";
    }

    private Curve curveParamFor(JWSAlgorithm algorithm) {
        if (JWSAlgorithm.ES384.equals(algorithm)) {
            return Curve.P_384;
        }
        if (JWSAlgorithm.ES512.equals(algorithm)) {
            return Curve.P_521;
        }
        return Curve.P_256;
    }

    private String requireSupportedAlgorithm(String algorithm) {
        boolean supported = SigningKeyMaterialValidator.isSupportedAlgorithm("RSA", algorithm)
                || SigningKeyMaterialValidator.isSupportedAlgorithm("EC", algorithm);
        if (!supported) {
            throw new IllegalArgumentException("generated signing key algorithm is not supported: " + algorithm);
        }
        return algorithm;
    }
}