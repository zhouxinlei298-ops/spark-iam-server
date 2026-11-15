package com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import com.github.sparkzxl.oauth.administration.shared.contract.application.RegisteredClientSnapshot;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 将 Apollo 租户/应用归属物化为不可变的租户上下文快照。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ClientTenantAdapter {

    /**
     * 转换为租户上下文。
     *
     * @param snapshot 快照参数
     * @return 处理结果
     */
    public ClientTenantContext toTenantContext(RegisteredClientSnapshot snapshot) {
        return new ClientTenantContext(
                snapshot.getTenantId().getValue(),
                snapshot.getApplicationId().getValue());
    }

    /**
     * 客户端租户上下文。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    public static final class ClientTenantContext {
        private final String tenantId;
        private final String applicationId;
        private final Map<String, Object> attributes;

        private ClientTenantContext(String tenantId, String applicationId) {
            this.tenantId = tenantId;
            this.applicationId = applicationId;
            Map<String, Object> values = new LinkedHashMap<>();
            values.put("tenant_id", tenantId);
            values.put("app_id", applicationId);
            this.attributes = Collections.unmodifiableMap(values);
        }

        /**
         * 租户ID。
         *
         * @return 字符串结果
         */
        public String tenantId() {
            return tenantId;
        }

        /**
         * 应用ID。
         *
         * @return 字符串结果
         */
        public String applicationId() {
            return applicationId;
        }

        /**
         * 属性。
         *
         * @return 键值对结果
         */
        public Map<String, Object> attributes() {
            return attributes;
        }
    }
}
