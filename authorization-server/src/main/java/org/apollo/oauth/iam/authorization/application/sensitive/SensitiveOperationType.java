package org.apollo.oauth.iam.authorization.application.sensitive;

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
 * <p>M1 仅登记 SQL_WORK_ORDER_EXECUTE；其余 20 个 P0 场景在 M2 按计划补全。</p>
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
            "执行 SQL 工单「{reference}」");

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
     * @param operationReference 操作引用（服务端数据，渲染前截断防注入展示）
     * @return 展示摘要
     */
    public String renderSummary(String operationReference) {
        String safeReference = operationReference == null ? ""
                : operationReference.replace("{", "(").replace("}", ")");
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
