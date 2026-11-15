package com.github.sparkzxl.oauth.iam.authorization.application.model;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;
import lombok.Data;

/**
 * 敏感操作步进挑战视图。
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
@Data
public class SensitiveOperationChallengeVO {

    /**
     * 挑战标识。
     */
    private String challengeId;

    /**
     * 可用验证方法（TOTP / SMS_OTP）。
     */
    private Set<String> methods = new LinkedHashSet<>();

    /**
     * 默认验证方法。
     */
    private String defaultMethod;

    /**
     * 挑战过期时间。
     */
    private Instant expiresAt;

    /**
     * 展示摘要（注册表模板渲染，供弹窗信任锚上屏）。
     */
    private String summary;

    /**
     * WebAuthn 断言选项（方法含 WEBAUTHN 时下发；challengeId/expiresAt/options）。
     */
    private java.util.Map<String, Object> webauthnOptions;

    /**
     * 知识步 hint（0013 §6，按默认方法口径；true=弹窗应先进入密码阶段；
     * 用户切换方法后以 verify 入口判定为准）。
     */
    private boolean knowledgeRequired;
}
