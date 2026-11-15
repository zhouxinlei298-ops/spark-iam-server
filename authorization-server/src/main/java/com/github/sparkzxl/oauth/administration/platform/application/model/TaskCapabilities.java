package com.github.sparkzxl.oauth.administration.platform.application.model;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * <p>
 * 任务能力摘要，供替换影响预检比较旧/新任务的 outcome、交互类型和条件评估器差异。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-05 19:30:00
 */
public final class TaskCapabilities {
    private final Set<String> outcomes;
    private final Set<String> interactionTypes;
    private final Set<String> evaluatorIds;

    /**
     * 创建任务能力摘要。
     *
     * @param outcomes         声明的 outcome 值集合
     * @param interactionTypes 声明的交互类型集合
     * @param evaluatorIds     声明的条件评估器标识集合
     */
    public TaskCapabilities(Set<String> outcomes, Set<String> interactionTypes, Set<String> evaluatorIds) {
        this.outcomes = immutable(outcomes);
        this.interactionTypes = immutable(interactionTypes);
        this.evaluatorIds = immutable(evaluatorIds);
    }

    /**
     * 结果。
     *
     * @return 结果列表，无匹配记录时为空
     */
    public Set<String> outcomes() {
        return outcomes;
    }

    /**
     * 交互类型。
     *
     * @return 结果列表，无匹配记录时为空
     */
    public Set<String> interactionTypes() {
        return interactionTypes;
    }

    /**
     * 评估器ID。
     *
     * @return 结果列表，无匹配记录时为空
     */
    public Set<String> evaluatorIds() {
        return evaluatorIds;
    }

    private static Set<String> immutable(Set<String> values) {
        return Collections.unmodifiableSet(new LinkedHashSet<String>(
                values == null ? Collections.emptySet() : values));
    }
}
