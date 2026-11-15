package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.iam.oidc.client.jwks.Jwk;
import com.github.sparkzxl.iam.oidc.client.jwks.JwkSet;
import com.nimbusds.jose.jwk.JWK;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import com.github.sparkzxl.oauth.iam.authorization.domain.IamSignKeyState;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.IamSignKeyRepository;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity.IamSignKey;

/**
 * <p>
 * 从 IAM 密钥元数据和受限文件读取的运行时受管 JWK Provider。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-15
 */
public final class DatabaseManagedSigningKeyProvider implements RefreshableManagedAuthorizationServerJwkProvider {
    private final IamSignKeyRepository repository;
    private final String issuer;
    private final Path root;
    private final AtomicReference<JwkSet> snapshot = new AtomicReference<JwkSet>();
    private final AtomicReference<String> lastRefreshError = new AtomicReference<String>();

    /**
     * DatabaseManagedSigningKeyProvider构造器。
     *
     * @param repository     repository参数
     * @param issuer         issuer参数
     * @param privateKeyRoot private键根参数
     */
    public DatabaseManagedSigningKeyProvider(IamSignKeyRepository repository, String issuer, String privateKeyRoot) {
        this.repository = repository;
        this.issuer = requireText(issuer, "issuer");
        this.root = Paths.get(requireText(privateKeyRoot, "privateKeyRoot")).toAbsolutePath().normalize();
        this.snapshot.set(load());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public JwkSet loadJwkSet() {
        return snapshot.get();
    }

    /**
     * 最近刷新错误。
     *
     * @return 字符串结果
     */
    public String lastRefreshError() {
        return lastRefreshError.get();
    }

    /**
     * 刷新。
     *
     */
    public void refresh() {
        try {
            JwkSet refreshed = load();
            snapshot.set(refreshed);
            lastRefreshError.set(null);
        } catch (RuntimeException exception) {
            lastRefreshError.set(exception.getClass().getSimpleName());
            throw exception;
        }
    }

    private JwkSet load() {
        List<Jwk> activeKeys = new ArrayList<Jwk>();
        List<Jwk> retiredKeys = new ArrayList<Jwk>();
        Set<String> activeAlgorithms = new HashSet<String>();
        for (IamSignKey key : repository.listByIssuer(issuer)) {
            IamSignKeyState state = state(key);
            if (state == IamSignKeyState.PUBLISHED || state == IamSignKeyState.REVOKED) {
                continue;
            }
            if (state == IamSignKeyState.ACTIVE) {
                if (!activeAlgorithms.add(key.getAlgorithm())) {
                    throw new IllegalStateException("only one ACTIVE managed signing key is allowed per algorithm");
                }
                activeKeys.add(read(key, true));
            } else {
                retiredKeys.add(read(key, false));
            }
        }
        if (activeKeys.isEmpty()) {
            throw new IllegalStateException("no ACTIVE managed signing key is available");
        }
        List<Jwk> keys = new ArrayList<Jwk>(activeKeys.size() + retiredKeys.size());
        keys.addAll(activeKeys);
        keys.addAll(retiredKeys);
        return new JwkSet(keys);
    }

    private Jwk read(IamSignKey key, boolean requirePrivate) {
        String location = requireText(key.getPrivateKeyLocation(), "private_key_location");
        if (location.startsWith("classpath:")) {
            throw new IllegalStateException("managed signing key cannot use classpath location");
        }
        Path path = Paths.get(location);
        if (!path.isAbsolute()) {
            throw new IllegalStateException("managed signing key location must be absolute");
        }
        path = path.normalize();
        if (!path.startsWith(root)) {
            throw new IllegalStateException("managed signing key location is outside configured root");
        }
        try {
            byte[] content = Files.readAllBytes(path);
            if (!sha256(content).equalsIgnoreCase(requireText(key.getContentSha256(), "content_sha256"))) {
                throw new IllegalStateException("managed signing key digest does not match");
            }
            JWK parsed = JWK.parse(new String(content, java.nio.charset.StandardCharsets.UTF_8));
            if (!key.getKeyId().equals(parsed.getKeyID()) || !key.getKeyType().equals(parsed.getKeyType().getValue())
                    || !key.getAlgorithm().equals(parsed.getAlgorithm() == null ? null : parsed.getAlgorithm().getName())
                    || (requirePrivate && !parsed.isPrivate())) {
                throw new IllegalStateException("managed signing key metadata does not match file");
            }
            return Jwk.fromNimbus(requirePrivate ? parsed : parsed.toPublicJWK());
        } catch (IOException | java.text.ParseException exception) {
            throw new IllegalStateException("managed signing key file is invalid", exception);
        }
    }

    private IamSignKeyState state(IamSignKey key) {
        try {
            return IamSignKeyState.valueOf(key.getState());
        } catch (Exception exception) {
            throw new IllegalStateException("managed signing key state is invalid", exception);
        }
    }

    private static String requireText(String value, String name) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalStateException(name + " must not be blank");
        }
        return value.trim();
    }

    private static String sha256(byte[] value) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(value);
            StringBuilder result = new StringBuilder(hash.length * 2);
            for (byte item : hash) {
                result.append(String.format("%02x", item & 0xff));
            }
            return result.toString();
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
