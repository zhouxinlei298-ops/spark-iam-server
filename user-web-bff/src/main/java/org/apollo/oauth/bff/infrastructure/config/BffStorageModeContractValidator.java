package org.apollo.oauth.bff.infrastructure.config;

import org.apollo.oauth.sharedkernel.storage.StorageMode;

/**
 * <p>
 * BFF 存储模式启动校验。
 * </p>
 *
 * <p>BFF 的登录事务（state、nonce、PKCE verifier、return path）与恢复预算必须跨实例共享：进程内存储会让
 * 多实例部署下的回调、并发恢复与实例切换随机失败。因此默认只允许 Redis，进程内存储必须由部署显式声明
 * {@code spark-iam.bff.allow-in-memory=true}（本地开发或单实例演示）才放行。</p>
 *
 * <p>这是 fail-closed 的：未配置该豁免时 {@code storage-mode=in-memory} 直接阻断启动，而不是退回内存实现。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-16
 */
public final class BffStorageModeContractValidator {

    /**
     * 进程内存储豁免开关。
     */
    public static final String ALLOW_IN_MEMORY_PROPERTY = "spark-iam.bff.allow-in-memory";

    /**
     * 创建并校验 BFF 存储模式契约。
     *
     * @param storageMode    配置的存储模式
     * @param allowInMemory  是否显式允许进程内存储
     * @throws IllegalStateException 选择进程内存储但未显式豁免时抛出
     */
    public BffStorageModeContractValidator(StorageMode storageMode, boolean allowInMemory) {
        if (storageMode == null) {
            throw new IllegalStateException("BFF storage mode is not configured");
        }
        if (storageMode == StorageMode.IN_MEMORY && !allowInMemory) {
            throw new IllegalStateException("BFF in-memory storage is not allowed: set "
                    + ALLOW_IN_MEMORY_PROPERTY + "=true only for local development or single-instance demos, "
                    + "otherwise use spark-iam.bff.storage-mode=redis. Multi-instance deployments must share "
                    + "login transactions and recovery budgets across nodes.");
        }
    }
}
