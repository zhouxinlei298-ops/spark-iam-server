package com.github.sparkzxl.oauth.administration.shared.application.port;

import java.util.Map;

/**
 * <p>
 * 敏感操作执行守卫端口
 * </p>
 *
 * <p>管理面执行端点在"廉价校验之后、纯副作用之前"调用本端口原子消费一次性步进证据
 * （051 方案 T3）。实现由 IAM authorization 域提供；控制器只依赖本端口，
 * 不直接引用 IAM 实现类型。全部失败路径 fail-closed 并出安全审计。</p>
 *
 * <p>场景名称与宿主注册表 {@code SensitiveOperationCatalog} 的枚举名一一对应，
 * 以本端口的场景常量为管理面侧唯一书写点，一致性由 CI 断言锁定。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
public interface SensitiveOperationGuardPort {

    /**
     * SQL 工单执行场景名（与后端注册表枚举名一致）。
     */
    String SQL_WORK_ORDER_EXECUTE = "SQL_WORK_ORDER_EXECUTE";
    /** 数据源配置写入（A-04）。 */
    String DATASOURCE_CONFIG_WRITE = "DATASOURCE_CONFIG_WRITE";
    /** 社交供应商 secret 写入（A-07）。 */
    String SOCIAL_PROVIDER_CONFIG_WRITE = "SOCIAL_PROVIDER_CONFIG_WRITE";
    /** OAuth Scope 写入（A-07）。 */
    String OAUTH_SCOPE_WRITE = "OAUTH_SCOPE_WRITE";
    /** Scope Claim 映射写入（A-07）。 */
    String CLAIM_MAPPER_WRITE = "CLAIM_MAPPER_WRITE";
    /** 租户登录策略写入（A-07）。 */
    String TENANT_POLICY_WRITE = "TENANT_POLICY_WRITE";
    /** 应用客户端域写入（A-07）。 */
    String APPLICATION_CLIENT_WRITE = "APPLICATION_CLIENT_WRITE";
    /** OSS 存储配置写入（A-07）。 */
    String OSS_STORAGE_CONFIG_WRITE = "OSS_STORAGE_CONFIG_WRITE";
    /** SQL 工单模板写入（A-05）。 */
    String WORK_ORDER_TEMPLATE_WRITE = "WORK_ORDER_TEMPLATE_WRITE";
    /** 客户端密钥签发。 */
    String CLIENT_SECRET_GENERATE = "CLIENT_SECRET_GENERATE";
    /** 客户端密钥轮换。 */
    String CLIENT_SECRET_ROTATE = "CLIENT_SECRET_ROTATE";
    /** 客户端密钥吊销。 */
    String CLIENT_SECRET_REVOKE = "CLIENT_SECRET_REVOKE";
    /** 签名密钥发布。 */
    String SIGNING_KEY_PUBLISH = "SIGNING_KEY_PUBLISH";
    /** 签名密钥激活。 */
    String SIGNING_KEY_ACTIVATE = "SIGNING_KEY_ACTIVATE";
    /** 签名密钥退役。 */
    String SIGNING_KEY_RETIRE = "SIGNING_KEY_RETIRE";
    /** 签名密钥吊销。 */
    String SIGNING_KEY_REVOKE = "SIGNING_KEY_REVOKE";
    /** 用户逻辑删除。 */
    String USER_DELETE = "USER_DELETE";
    /** 用户物理删除。 */
    String USER_PHYSICAL_DELETE = "USER_PHYSICAL_DELETE";
    /** 重置他人密码。 */
    String USER_PASSWORD_RESET = "USER_PASSWORD_RESET";
    /** 租户删除。 */
    String TENANT_DELETE = "TENANT_DELETE";
    /** 租户聚合初始化。 */
    String TENANT_BOOTSTRAP = "TENANT_BOOTSTRAP";
    /** 企业删除。 */
    String ENTERPRISE_DELETE = "ENTERPRISE_DELETE";
    /** OSS 存储配置删除。 */
    String OSS_STORAGE_CONFIG_DELETE = "OSS_STORAGE_CONFIG_DELETE";
    /** 应用删除。 */
    String APPLICATION_DELETE = "APPLICATION_DELETE";
    /** 数据保护模式切换。 */
    String DATA_PROTECTION_MODE_SWITCH = "DATA_PROTECTION_MODE_SWITCH";
    /** 数据保护全量任务创建。 */
    String DATA_PROTECTION_TASK_CREATE = "DATA_PROTECTION_TASK_CREATE";
    /** 平台认证流发布。 */
    String PLATFORM_FLOW_PUBLISH = "PLATFORM_FLOW_PUBLISH";
    /** 平台认证流退役。 */
    String PLATFORM_FLOW_RETIRE = "PLATFORM_FLOW_RETIRE";
    /** 客户端配置漂移修复。 */
    String CLIENT_CONFIG_DRIFT_APPLY = "CLIENT_CONFIG_DRIFT_APPLY";

    /**
     * 消费一次性执行证据（enforce-only：缺证据 / 已消费 / 参数被改一律拒绝）。
     *
     * @param operationType      场景名（注册表枚举名）
     * @param operationReference 操作引用
     * @param params             请求参数（实现按注册表声明重算哈希）
     * @return 执行凭据，调用方应经 {@link #executeAndReport} 包裹业务动作以补 EXECUTED 审计
     * @throws SensitiveOperationException 缺证据 / 已消费 / 参数被改时抛出
     *         （宿主统一异常，由管理面全局异常处理器渲染）
     */
    SensitiveOperationExecutionTicket requireExecutionPermission(String operationType,
                                                                 String operationReference,
                                                                 Map<String, String> params);

    /**
     * 业务执行结束后补 EXECUTED 审计（成功与失败都记录）。
     *
     * @param ticket    requireExecutionPermission 返回的执行凭据
     * @param succeeded 业务执行是否成功
     */
    void reportExecution(SensitiveOperationExecutionTicket ticket, boolean succeeded);

    /**
     * 以执行凭据包裹业务动作并自动补 EXECUTED 审计（051 方案 §4.6 G3）。
     *
     * <p>动作正常返回补 EXECUTED(true)，抛出 RuntimeException 补 EXECUTED(false) 后原样
     * 传播。管理面执行端点（T3 顺序的证据消费之后、纯副作用阶段）统一使用本方法，
     * 避免逐端点手写 try/catch 回调遗漏。</p>
     *
     * @param ticket requireExecutionPermission 返回的执行凭据
     * @param action 业务动作（消费后阶段，应只含纯副作用）
     * @param <T>    动作返回类型
     * @return 动作返回值
     */
    default <T> T executeAndReport(SensitiveOperationExecutionTicket ticket,
                                   java.util.function.Supplier<T> action) {
        try {
            T result = action.get();
            reportExecution(ticket, true);
            return result;
        } catch (RuntimeException exception) {
            reportExecution(ticket, false);
            throw exception;
        }
    }
}
