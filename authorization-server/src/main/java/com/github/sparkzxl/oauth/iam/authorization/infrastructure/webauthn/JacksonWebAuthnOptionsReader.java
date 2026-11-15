package com.github.sparkzxl.oauth.iam.authorization.infrastructure.webauthn;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.Map;
import com.github.sparkzxl.oauth.iam.authorization.application.port.WebAuthnOptionsReader;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 基于 Jackson 的 WebAuthn options JSON 适配器。
 * </p>
 * <p>
 * 解析失败统一收敛为不含原始 JSON 内容的 {@link IllegalStateException}，避免把 options 文本带进
 * 错误响应或日志。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class JacksonWebAuthnOptionsReader implements WebAuthnOptionsReader {

    private static final ObjectMapper JSON = new ObjectMapper();

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> read(String optionsJson) {
        if (optionsJson == null || optionsJson.trim().isEmpty()) {
            throw new IllegalStateException("WebAuthn options are missing");
        }
        try {
            Map<String, Object> options = JSON.readValue(optionsJson, new TypeReference<Map<String, Object>>() {
            });
            if (options == null) {
                throw new IllegalStateException("WebAuthn options are invalid");
            }
            if (options.size() == 1 && options.get("publicKey") instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> publicKey = (Map<String, Object>) options.get("publicKey");
                return new LinkedHashMap<>(publicKey);
            }
            return new LinkedHashMap<>(options);
        } catch (com.fasterxml.jackson.core.JsonProcessingException exception) {
            throw new IllegalStateException("WebAuthn options are invalid", exception);
        }
    }
}
