package com.github.sparkzxl.oauth.iam.authorization.domain;

/**
 * <p>
 * IAM 签名密钥生命周期状态。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-15
 */
public enum IamSignKeyState {
    PUBLISHED,
    ACTIVE,
    RETIRED,
    REVOKED
}
