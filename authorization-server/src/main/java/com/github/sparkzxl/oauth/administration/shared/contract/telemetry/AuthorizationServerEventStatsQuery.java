package com.github.sparkzxl.oauth.administration.shared.contract.telemetry;

import com.github.sparkzxl.iam.server.event.AuthorizationServerEventType;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * <p>
 * 授权服务器事件统计查询：供管理面读取授权服务器维度的可观测事件数量
 * </p>
 *
 * <p>由遥测子域提供实现；管理面只依赖本契约，不直接依赖授权面的实现。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-12-26
 */
public interface AuthorizationServerEventStatsQuery {

    /**
     * 统计自指定时刻起各授权服务器事件类型的数量
     *
     * @param since 起始时刻（含）
     * @return 事件类型到数量的映射；该时间段内没有事件时为空映射
     */
    Map<AuthorizationServerEventType, Long> countSince(LocalDateTime since);
}
