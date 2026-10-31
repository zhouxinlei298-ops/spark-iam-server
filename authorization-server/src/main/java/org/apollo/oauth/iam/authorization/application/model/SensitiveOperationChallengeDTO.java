package org.apollo.oauth.iam.authorization.application.model;

import java.util.Map;
import javax.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 敏感操作步进挑战创建请求。
 *
 * <p>前端只传原始业务参数；参数归一与 operationHash 由服务端按注册表声明计算，
 * 前端不接触哈希。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
@Data
public class SensitiveOperationChallengeDTO {

    /**
     * 场景名称（注册表枚举名）。
     */
    @NotBlank(message = "场景名称不能为空")
    private String operationType;

    /**
     * 操作引用（服务端业务标识，如工单号）。
     */
    @NotBlank(message = "操作引用不能为空")
    private String operationReference;

    /**
     * 参与操作哈希的请求参数（名称 → 原始值）。
     */
    private Map<String, String> params;

    /**
     * 首选验证方法（TOTP / SMS_OTP）；可空，默认按策略；SMS 首选会即时发码。
     */
    private String preferredMethod;
}
