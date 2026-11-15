package com.github.sparkzxl.oauth.administration.oauth.application.port;

import java.util.Optional;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationVerificationPolicyCommand;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationVerificationPolicyDefinition;

/**
 * <p>
 * 应用附加验证策略管理读写端口。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-16
 */
public interface ApplicationVerificationPolicyAdministrationStore {

    /**
     * 查询租户内的应用策略。
     *
     * @param tenantId 租户 ID
     * @param appId    应用 ID
     * @return 策略定义；未配置时为空
     */
    Optional<ApplicationVerificationPolicyDefinition> find(String tenantId, String appId);

    /**
     * 新增或更新策略。
     *
     * @param tenantId 租户 ID
     * @param command  写入命令
     * @return 保存后的策略定义
     */
    ApplicationVerificationPolicyDefinition save(String tenantId, ApplicationVerificationPolicyCommand command);
}
