package com.github.sparkzxl.oauth.iam.telemetry.application.model;

/**
 * <p>
 * Flow 可靠安全审计的受信上下文。
 * </p>
 *
 * <p>所有字段必须由已加载的 Flow 定义、已发布版本或租户选择记录构造；此对象不接受
 * 浏览器提交的图编辑内容。租户和主体原值仅在进程内用于生成不可逆引用，不能直接写入
 * 审计事件。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-16
 */
public final class FlowSecurityAuditContext {

    private final String flowKey;
    private final String flowType;
    private final Integer version;
    private final String contentHash;
    private final Integer previousVersion;
    private final String tenantId;
    private final String actorId;
    private final String correlationId;

    private FlowSecurityAuditContext(String flowKey, String flowType, Integer version, String contentHash,
                                     Integer previousVersion, String tenantId, String actorId,
                                     String correlationId) {
        this.flowKey = flowKey;
        this.flowType = flowType;
        this.version = version;
        this.contentHash = contentHash;
        this.previousVersion = previousVersion;
        this.tenantId = tenantId;
        this.actorId = actorId;
        this.correlationId = correlationId;
    }

    /**
     * 创建已发布 Flow 的审计上下文。
     *
     * @param flowKey         已加载定义的稳定键
     * @param flowType        已加载定义的 Flow 类型
     * @param version         已发布定义的版本
     * @param contentHash     服务端重算并写入定义的内容摘要
     * @param previousVersion 发布前当前版本；首次发布时为 null
     * @param tenantId        已加载定义所属租户；平台默认 Flow 为 null
     * @param actorId         服务端认证上下文中的操作主体；仅用于计算引用
     * @param correlationId   服务端请求关联标识
     * @return FlowSecurityAuditContext
     */
    public static FlowSecurityAuditContext published(String flowKey, String flowType, Integer version,
                                                     String contentHash, Integer previousVersion, String tenantId,
                                                     String actorId, String correlationId) {
        return new FlowSecurityAuditContext(flowKey, flowType, version, contentHash, previousVersion,
                tenantId, actorId, correlationId);
    }

    /**
     * 创建已恢复平台默认 Flow 的审计上下文。
     *
     * @param flowKey       恢复前已加载的自定义 Flow 稳定键
     * @param flowType      已加载租户选择的 Flow 类型
     * @param version       恢复前已发布自定义版本；未知时为 null
     * @param contentHash   恢复前已发布自定义版本摘要；未知时为 null
     * @param tenantId      已加载租户选择所属租户
     * @param actorId       服务端认证上下文中的操作主体；仅用于计算引用
     * @param correlationId 服务端请求关联标识
     * @return FlowSecurityAuditContext
     */
    public static FlowSecurityAuditContext defaultRestored(String flowKey, String flowType, Integer version,
                                                           String contentHash, String tenantId, String actorId,
                                                           String correlationId) {
        return new FlowSecurityAuditContext(flowKey, flowType, version, contentHash, version,
                tenantId, actorId, correlationId);
    }

    /**
     * 获取 Flow 稳定键。
     *
     * @return Flow 稳定键
     */
    public String flowKey() {
        return flowKey;
    }

    /**
     * 获取 Flow 类型。
     *
     * @return Flow 类型
     */
    public String flowType() {
        return flowType;
    }

    /**
     * 获取已加载的 Flow 版本。
     *
     * @return Flow 版本；未知时为 null
     */
    public Integer version() {
        return version;
    }

    /**
     * 获取服务端计算的内容摘要。
     *
     * @return 内容摘要；未知时为 null
     */
    public String contentHash() {
        return contentHash;
    }

    /**
     * 获取发布前版本。
     *
     * @return 前序版本；首次发布时为 null
     */
    public Integer previousVersion() {
        return previousVersion;
    }

    /**
     * 获取仅用于生成审计引用的租户标识。
     *
     * @return 租户标识；平台默认 Flow 时为 null
     */
    public String tenantId() {
        return tenantId;
    }

    /**
     * 获取仅用于生成审计引用的服务端主体标识。
     *
     * @return 服务端主体标识；未知时为 null
     */
    public String actorId() {
        return actorId;
    }

    /**
     * 获取服务端请求关联标识。
     *
     * @return 请求关联标识；无请求上下文时为 null
     */
    public String correlationId() {
        return correlationId;
    }
}
