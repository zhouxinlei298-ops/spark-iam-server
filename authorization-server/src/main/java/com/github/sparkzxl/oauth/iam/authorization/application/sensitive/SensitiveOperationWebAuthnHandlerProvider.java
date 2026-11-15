package com.github.sparkzxl.oauth.iam.authorization.application.sensitive;

import com.github.sparkzxl.iam.authentication.VerificationMethodHandler;

/**
 * 敏感操作步进专用 WebAuthn 处理器端口。
 *
 * <p>步进仪式在管理员工作租户上下文中按主体归属租户读写 Passkey 与挑战，与登录 / 附加验证共享路径
 * 隔离：宿主以独立存储装配一个私有 {@link VerificationMethodHandler}（不注册进
 * {@code VerificationMethodRegistry}，避免与共享处理器重复登记 WEBAUTHN 方法）。隔离边界由
 * P5 契约测试限定：仅步进链路允许触碰 {@code ForStepUp} 存储方法。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-01
 */
public interface SensitiveOperationWebAuthnHandlerProvider {

    /**
     * 提供步进专用处理器实例。
     *
     * @return 步进专用 WebAuthn 处理器（每次返回同一实例）
     */
    VerificationMethodHandler stepUpHandler();
}
