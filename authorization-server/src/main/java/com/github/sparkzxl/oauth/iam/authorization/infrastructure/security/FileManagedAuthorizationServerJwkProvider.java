package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.iam.oidc.client.jwks.Jwk;
import com.github.sparkzxl.iam.oidc.client.jwks.JwkSet;
import com.nimbusds.jose.jwk.JWK;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Paths;
import java.text.ParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;

/**
 * 文件Managed授权ServerJWK提供者。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
public final class FileManagedAuthorizationServerJwkProvider
        implements ManagedAuthorizationServerJwkProvider {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private static final String CLASSPATH_PREFIX = "classpath:";

    private final Resource jwkSetResource;

    /**
     * FileManagedAuthorizationServerJwkProvider构造器。
     *
     * @param jwkSetLocation JWKSetLocation参数
     */
    public FileManagedAuthorizationServerJwkProvider(String jwkSetLocation) {
        if (jwkSetLocation == null || jwkSetLocation.trim().isEmpty()) {
            throw new IllegalArgumentException("jwkSetLocation must not be blank");
        }
        String location = jwkSetLocation.trim();
        this.jwkSetResource = location.startsWith(CLASSPATH_PREFIX)
                ? new ClassPathResource(location.substring(CLASSPATH_PREFIX.length()))
                : new FileSystemResource(Paths.get(location).toAbsolutePath().normalize());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public JwkSet loadJwkSet() {
        try {
            if (!jwkSetResource.exists() || !jwkSetResource.isReadable()) {
                throw new IllegalStateException("Managed JWK Set resource is not readable");
            }
            Map<String, Object> document;
            try (InputStream input = jwkSetResource.getInputStream()) {
                document = OBJECT_MAPPER.readValue(input, new TypeReference<Map<String, Object>>() {
                });
            }
            Object rawKeys = document.get("keys");
            if (!(rawKeys instanceof List)) {
                throw new IllegalStateException("Managed JWK Set does not contain a keys array");
            }
            List<Jwk> keys = new ArrayList<>();
            for (Object rawKey : (List<?>) rawKeys) {
                if (!(rawKey instanceof Map)) {
                    throw new IllegalStateException("Managed JWK Set contains an invalid key entry");
                }
                Map<String, Object> parameters = new LinkedHashMap<>((Map<String, Object>) rawKey);
                JWK.parse(parameters);
                keys.add(new Jwk(value(parameters, "kty"), value(parameters, "kid"),
                        value(parameters, "use"), value(parameters, "alg"), parameters));
            }
            return new JwkSet(keys);
        } catch (IOException | ParseException ex) {
            throw new IllegalStateException("Failed to load managed JWK Set resource", ex);
        }
    }

    @SuppressWarnings("unchecked")
    private String value(Map<String, Object> parameters, String name) {
        Object value = parameters.get(name);
        return value == null ? null : String.valueOf(value);
    }
}
