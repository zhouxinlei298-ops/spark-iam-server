package org.apollo.oauth.iam.protocol.infrastructure.security;

import com.github.sparkzxl.core.constant.BaseContextConstants;
import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.OauthContextHolder;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.iam.protocol.application.port.CurrentActorProvider;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 从受信 OauthContext 读取当前操作者
 * </p>
 * <p>
 * 只消费请求边界绑定一次的 {@code OauthContext}（{@code /admin/**} 由
 * {@code SparkIamAdminBearerInterceptor} 绑定），不直接读写宿主 ThreadLocal：缺少受信上下文或主体为空时
 * fail-closed，避免把"未知操作者"静默写成审计里的默认主体。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-23 00:00:00
 */
@Component
public class RequestContextActorProvider implements CurrentActorProvider {

    /**
     * {@inheritDoc}
     */
    @Override
    public String requiredActorSubjectId() {
        OauthContext context = OauthContextHolder.current()
                .orElseThrow(() -> new IllegalStateException("Authenticated request context is required"));
        String subject = context.attribute(BaseContextConstants.JWT_KEY_USER_ID);
        if (StringUtils.isBlank(subject)) {
            throw new IllegalStateException("Authenticated request context is incomplete");
        }
        return subject;
    }
}
