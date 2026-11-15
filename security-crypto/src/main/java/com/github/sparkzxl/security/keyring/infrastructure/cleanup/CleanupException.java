package com.github.sparkzxl.security.keyring.infrastructure.cleanup;

/**
 * 受控密钥环清理异常。
 *
 * @author zhouxinlei
 * @see com.github.sparkzxl.security.keyring.api.SecurityKeyPurpose
 * @since 2026-10-07
 */
public final class CleanupException extends IllegalStateException {
    /**
     * 创建配置或基础设施对象；只在受控边界保存所需依赖。
     *
     * @param category 可公开的固定错误分类
     */
    public CleanupException(String category) {
        super(category);
    }
}
