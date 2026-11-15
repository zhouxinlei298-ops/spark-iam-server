package com.github.sparkzxl.oauth.iam.authorization.infrastructure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.InteractionCompletion;
import org.junit.jupiter.api.Test;

/**
 * 验证交互完成回执载荷的 JSON 契约。
 *
 * <p>{@code @JsonCreator} 参数只参与反序列化，不会注册为可序列化属性；若载荷字段缺少
 * 字段级 {@code @JsonProperty}，用默认 {@link ObjectMapper} 写入会抛
 * {@code FAIL_ON_EMPTY_BEANS}，回执永远写不进 Redis，而查询侧只会看到「回执缺失」，
 * 缺陷被伪装成正常的 TTL 过期。本测试用生产同款默认序列化器锁定该契约。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-02
 */
class RedisInteractionCompletionPayloadTest {

    /**
     * 生产同款序列化器：{@code JacksonConfig} 关闭了 {@code FAIL_ON_EMPTY_BEANS}，
     * 因此「无可序列化属性」不会报错，而是静默写成 {@code {}}——这正是线上症状。
     */
    private final ObjectMapper objectMapper = new ObjectMapper()
            .disable(com.fasterxml.jackson.databind.SerializationFeature.FAIL_ON_EMPTY_BEANS);

    /** 载荷必须能被生产同款序列化器写成四个稳定字段，而不是空对象。 */
    @Test
    void payloadSerializesAllStableFields() throws Exception {
        InteractionCompletion completion =
                new InteractionCompletion("interaction-1", "42", "platform-iam", "apollo-iam-bff");

        String json = objectMapper.writeValueAsString(
                RedisInteractionCompletionStore.CompletionPayload.from(completion));

        JsonNode node = objectMapper.readTree(json);
        assertEquals("interaction-1", node.get("interactionId").asText());
        assertEquals("42", node.get("subject").asText());
        assertEquals("platform-iam", node.get("tenantId").asText());
        assertEquals("apollo-iam-bff", node.get("clientId").asText());
    }

    /** 写入载荷必须能反序列化回同一回执，保证查询侧还原主体。 */
    @Test
    void payloadRoundTripsBackToDomain() throws Exception {
        InteractionCompletion completion =
                new InteractionCompletion("interaction-1", "42", "platform-iam", "apollo-iam-bff");
        String json = objectMapper.writeValueAsString(
                RedisInteractionCompletionStore.CompletionPayload.from(completion));

        InteractionCompletion restored = objectMapper
                .readValue(json, RedisInteractionCompletionStore.CompletionPayload.class)
                .toDomain();

        assertEquals(completion.interactionId(), restored.interactionId());
        assertEquals(completion.subject(), restored.subject());
        assertEquals(completion.tenantId(), restored.tenantId());
        assertEquals(completion.clientId(), restored.clientId());
    }

    /** 空客户端标识也必须原样往返，不得因缺省字段破坏契约。 */
    @Test
    void payloadKeepsNullClientId() throws Exception {
        InteractionCompletion completion =
                new InteractionCompletion("interaction-2", "42", "platform-iam", null);
        String json = objectMapper.writeValueAsString(
                RedisInteractionCompletionStore.CompletionPayload.from(completion));

        assertTrue(json.contains("\"clientId\":null"));
        assertEquals(null, objectMapper
                .readValue(json, RedisInteractionCompletionStore.CompletionPayload.class)
                .toDomain()
                .clientId());
    }
}
