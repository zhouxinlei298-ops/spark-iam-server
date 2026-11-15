package com.github.sparkzxl.oauth.iam.authorization.application.sensitive;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 敏感操作场景注册表（一处声明，编译期限定，见 051 方案 §4.1 / D7）。
 *
 * <p>挑战创建、因子验证与执行守卫三处都从本注册表取场景定义：tier 决定确认强度，
 * {@code hashParams} 声明参与 operationHash 的请求参数名，{@code summaryTemplate}
 * 供审计与前端弹窗展示（{@code {reference}} 占位符替换为操作引用）。
 * 新增场景只加枚举行，并同步执行端点守卫、前端场景常量与 CI 一致性断言。</p>
 *
 * <p>M2 已登记全部 21 个 P0 场景；密钥材料（privateJwk）、密码等执行载荷不进 hash。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
public enum SensitiveOperationType {

    /**
     * SQL 工单执行：按工单执行目标库 SQL，属破坏性数据操作。
     *
     * <p>hashParams 只含 {@code id}：executorName/executorPhone 是执行轨迹元数据，
     * 不参与操作语义，纳入会因修改执行人信息而作废已验证证据。</p>
     */
    SQL_WORK_ORDER_EXECUTE(Tier.TIER_1, Collections.singletonList("id"),
            "执行 SQL 工单「{reference}」"),

    /**
     * 数据源配置写入（保存/更新/删除，A-04）：目标地址可驱动服务端出站 JDBC 连接（SSRF 面）。
     *
     * <p>hashParams 含 code：数据源业务编码；delete 端点以 id 字符串作为 code 引用参与。</p>
     */
    DATASOURCE_CONFIG_WRITE(Tier.TIER_1, Collections.singletonList("code"),
            "写入数据源配置「{reference}」"),

    /**
     * SQL 工单模板写入（A-05/A-11）：模板是全局表，错误或恶意模板影响所有租户工单执行。
     *
     * <p>hashParams 含 code：模板业务编码。</p>
     */
    WORK_ORDER_TEMPLATE_WRITE(Tier.TIER_1, Collections.singletonList("code"),
            "写入 SQL 工单模板「{reference}」"),

    /**
     * 社交供应商 secret 写入（A-07 附录 B：/{id}/secret）。
     *
     * <p>hashParams 含 id：供应商配置主键（路径变量）。</p>
     */
    SOCIAL_PROVIDER_CONFIG_WRITE(Tier.TIER_2, Collections.singletonList("id"),
            "写入社交供应商「{reference}」的 secret"),

    /**
     * OAuth Scope 写入（A-07：全局表面，平台级协议配置）。
     */
    OAUTH_SCOPE_WRITE(Tier.TIER_1, Collections.singletonList("id"),
            "写入 OAuth Scope「{reference}」"),

    /**
     * Scope↔Claim 映射写入（A-07：全局表面）。
     */
    CLAIM_MAPPER_WRITE(Tier.TIER_1, Collections.singletonList("id"),
            "写入 Scope Claim 映射「{reference}」"),

    /**
     * 租户登录策略写入（A-07：影响租户登录链路）。
     */
    TENANT_POLICY_WRITE(Tier.TIER_1, Collections.singletonList("id"),
            "写入租户登录策略「{reference}」"),

    /**
     * 应用客户端域写入（A-07 附录 B：client、client-scope、security-policy、token-policy）。
     */
    APPLICATION_CLIENT_WRITE(Tier.TIER_2, Collections.singletonList("id"),
            "写入应用客户端配置「{reference}」"),

    /**
     * OSS 存储配置写入（A-07：全局表面）。
     */
    OSS_STORAGE_CONFIG_WRITE(Tier.TIER_1, Collections.singletonList("id"),
            "写入 OSS 存储配置「{reference}」"),

    /** 客户端密钥签发：hashParams 含 appId 与 expiresAt。 */
    CLIENT_SECRET_GENERATE(Tier.TIER_2, Arrays.asList("appId", "expiresAt"),
            "签发应用「{reference}」的客户端密钥"),

    /** 客户端密钥轮换。 */
    CLIENT_SECRET_ROTATE(Tier.TIER_2, Arrays.asList("appId", "expiresAt"),
            "轮换应用「{reference}」的客户端密钥"),

    /** 客户端密钥吊销：引用为密钥记录主键。 */
    CLIENT_SECRET_REVOKE(Tier.TIER_2, Collections.singletonList("id"),
            "吊销客户端密钥记录「{reference}」"),

    /** 签名密钥发布：私钥材料（privateJwk）不进 hash。 */
    SIGNING_KEY_PUBLISH(Tier.TIER_1, Arrays.asList("keyId", "reasonCode"),
            "发布签名密钥「{reference}」"),

    /** 签名密钥激活。 */
    SIGNING_KEY_ACTIVATE(Tier.TIER_1, Arrays.asList("id", "stateVersion", "reasonCode"),
            "激活签名密钥「{reference}」"),

    /** 签名密钥退役。 */
    SIGNING_KEY_RETIRE(Tier.TIER_1, Arrays.asList("id", "stateVersion", "reasonCode"),
            "退役签名密钥「{reference}」"),

    /** 签名密钥吊销。 */
    SIGNING_KEY_REVOKE(Tier.TIER_1, Arrays.asList("id", "stateVersion", "reasonCode"),
            "吊销签名密钥「{reference}」"),

    /** 用户逻辑删除。 */
    USER_DELETE(Tier.TIER_2, Collections.singletonList("id"),
            "删除用户「{reference}」"),

    /** 用户物理删除。 */
    USER_PHYSICAL_DELETE(Tier.TIER_2, Collections.singletonList("id"),
            "物理删除用户「{reference}」"),

    /** 重置他人密码：密码值是执行载荷，不进 hash。 */
    USER_PASSWORD_RESET(Tier.TIER_2, Collections.singletonList("id"),
            "重置用户「{reference}」的密码"),

    /** 租户删除。 */
    TENANT_DELETE(Tier.TIER_1, Collections.singletonList("id"),
            "删除租户「{reference}」"),

    /** 租户聚合初始化：tenantId 为空时服务端生成；requestKey 绑定同一创建请求及其派生应用分支。 */
    TENANT_BOOTSTRAP(Tier.TIER_1, Arrays.asList("tenantId", "name", "requestKey"),
            "初始化租户「{reference}」"),

    /** 企业删除（物理删 + 数据保护清理，影响该企业认证状态）。 */
    ENTERPRISE_DELETE(Tier.TIER_2, Collections.singletonList("id"),
            "删除企业「{reference}」"),

    /** OSS 存储配置删除（purpose 绑定的上传/访问能力失效，配置经 Nacos 发布）。 */
    OSS_STORAGE_CONFIG_DELETE(Tier.TIER_1, Arrays.asList("id", "version"),
            "删除 OSS 存储配置「{reference}」"),

    /** 应用删除（级联清除 client/密钥配置/scope 授权，接入方立即断线）。 */
    APPLICATION_DELETE(Tier.TIER_1, Collections.singletonList("id"),
            "删除应用「{reference}」"),

    /** 数据保护运行模式切换：全局操作，无单一实体引用。 */
    DATA_PROTECTION_MODE_SWITCH(Tier.TIER_1,
            Arrays.asList("expectedVersion", "featureStatus", "runtimeMode", "taskId"),
            "切换数据保护运行模式"),

    /** 数据保护全量任务创建。 */
    DATA_PROTECTION_TASK_CREATE(Tier.TIER_1, Arrays.asList("operationType", "reasonCode"),
            "创建数据保护全量任务（{reference}）"),

    /** 平台默认认证流发布。 */
    PLATFORM_FLOW_PUBLISH(Tier.TIER_1, Arrays.asList("id", "lockVersion"),
            "发布平台认证流草稿「{reference}」"),

    /** 平台默认认证流版本退役。 */
    PLATFORM_FLOW_RETIRE(Tier.TIER_1, Arrays.asList("flowKey", "version"),
            "退役平台认证流「{reference}」"),

    /** 客户端配置漂移一键修复：categories 以排序逗号串参与 hash。 */
    CLIENT_CONFIG_DRIFT_APPLY(Tier.TIER_1, Arrays.asList("fingerprint", "categories"),
            "应用客户端配置漂移修复「{reference}」");

    /**
     * 确认强度分级（051 方案 §4.4）。
     *
     * <p>D1：Passkey 步进仪式落地前，Tier-1 临时以 {@code mfa} 级放行（TOTP/SMS + 会话
     * 知识因子即可达成）；M3 随 WebAuthn 步进升级为 {@code mfa-strong} 并同步本表。</p>
     */
    enum Tier {
        /** 强多因素（当前按 D1 临时降为 mfa 级执行）。 */
        TIER_1,
        /** 多因素。 */
        TIER_2
    }

    private final Tier tier;
    private final Set<String> hashParams;
    private final String summaryTemplate;

    SensitiveOperationType(Tier tier, java.util.List<String> hashParams, String summaryTemplate) {
        this.tier = tier;
        this.hashParams = Collections.unmodifiableSet(new LinkedHashSet<>(hashParams));
        this.summaryTemplate = summaryTemplate;
    }

    /**
     * 读取确认强度分级。
     *
     * @return 分级
     */
    public Tier tier() {
        return tier;
    }

    /**
     * 读取参与 operationHash 的请求参数名清单（声明顺序不敏感，计算时按名称排序）。
     *
     * @return 不可变参数名集合
     */
    public Set<String> hashParams() {
        return hashParams;
    }

    /**
     * 读取脱敏摘要模板。
     *
     * @return 摘要模板，{@code {reference}} 为操作引用占位符
     */
    public String summaryTemplate() {
        return summaryTemplate;
    }

    /**
     * 渲染脱敏摘要。
     *
     * <p>051 评审修复：引用先做 120 字符截断再替换大括号，落实"渲染前截断"承诺，
     * 防超长引用经挑战响应与审计事件外泄放大。</p>
     *
     * @param operationReference 操作引用（服务端数据，渲染前截断防注入展示）
     * @return 展示摘要
     */
    public String renderSummary(String operationReference) {
        String safeReference = operationReference == null ? ""
                : operationReference.replace("{", "(").replace("}", ")");
        if (safeReference.length() > 120) {
            safeReference = safeReference.substring(0, 120) + "…";
        }
        return summaryTemplate.replace("{reference}", safeReference);
    }

    /**
     * 按名称解析场景。
     *
     * @param name 场景名称
     * @return 场景；未登记时返回 {@code null}（调用方必须 fail-closed）
     */
    public static SensitiveOperationType parse(String name) {
        if (name == null || name.trim().isEmpty()) {
            return null;
        }
        return Arrays.stream(values())
                .filter(type -> type.name().equals(name.trim()))
                .findFirst()
                .orElse(null);
    }
}
