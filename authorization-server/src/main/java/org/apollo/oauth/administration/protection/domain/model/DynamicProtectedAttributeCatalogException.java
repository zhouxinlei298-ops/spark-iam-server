package org.apollo.oauth.administration.protection.domain.model;

/**
 * 动态受保护属性目录配置异常。
 *
 * <p>异常消息只描述配置校验失败原因和配置位置，不携带历史明文、密文、掩码或精确索引。
 * 应用启动阶段抛出本异常必须阻止服务以部分保护状态启动。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
public class DynamicProtectedAttributeCatalogException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * DynamicProtectedAttributeCatalogException构造器。
     *
     * @param message 消息参数
     */
    public DynamicProtectedAttributeCatalogException(String message) {
        super(message);
    }

    /**
     * DynamicProtectedAttributeCatalogException构造器。
     *
     * @param message 消息参数
     * @param cause   cause参数
     */
    public DynamicProtectedAttributeCatalogException(String message, Throwable cause) {
        super(message, cause);
    }
}
