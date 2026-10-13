package org.apollo.oauth.iam.federation.social.login.domain.model;

import java.util.Map;
import org.apache.commons.lang3.StringUtils;

/**
 * Server-owned binding between the framework generated social authorization state and an authorization
 * interaction.
 *
 * <p>SparkIAM 独占协议 state：state 由框架生成，Apollo 只保存 {@code state -> interactionId} 的服务端
 * 关联，并在回调时用 {@link #matches(Map, String)} 复核该关联，不再自行拼接或解释 state。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
public final class SocialInteractionState {

    public static final String ATTRIBUTE = "apollo_social_state";

    private SocialInteractionState() {
    }

    /**
     * 判断交互保存的框架 state 是否与回调 state 一致
     *
     * @param attributes 交互属性
     * @param state      回调携带的 state
     * @return 一致时返回 true
     */
    public static boolean matches(Map<String, Object> attributes, String state) {
        Object storedState = attributes == null ? null : attributes.get(ATTRIBUTE);
        return storedState instanceof String && StringUtils.equals(state, (String) storedState);
    }
}
