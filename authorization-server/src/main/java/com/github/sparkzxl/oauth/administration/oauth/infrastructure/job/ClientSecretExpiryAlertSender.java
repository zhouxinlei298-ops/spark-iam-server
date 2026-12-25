package com.github.sparkzxl.oauth.administration.oauth.infrastructure.job;

import com.github.sparkzxl.alarm.entity.AlarmRequest;
import com.github.sparkzxl.alarm.enums.MessageSubType;
import com.github.sparkzxl.alarm.send.AlarmClient;
import com.google.common.collect.Maps;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.config.ClientSecretExpiryReminderProperties;

/**
 * <p>
 * 客户端密钥到期提醒通知发送器（0014 到期治理）。
 * </p>
 *
 * <p>复用现有 {@code AlarmClient} 运维告警（robot 走 {@code expiry-reminder.robot-id}，
 * 默认 {@code error}）。消息只含 appId/appName/secretHint 尾 4 位/签发与到期时间/剩余天数/
 * 轮换指引，<b>绝不携带</b> secret 明文、哈希或任何密钥材料与文件路径。
 * AlarmClient 未装配（本地无 alarm 配置）或 robot 缺失/发送失败时降级为仅日志
 * 与管理端展示，返回 false 由任务记入台账重试，不阻断、不抛出。</p>
 *
 * @author zhouxinlei
 * @since 2026-12-24
 */
@Slf4j
@Component
public class ClientSecretExpiryAlertSender {

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final AlarmClient alarmClient;

    private final ClientSecretExpiryReminderProperties properties;

    /**
     * 创建发送器。
     *
     * @param alarmClient alarm 客户端；本地无 alarm 装配时为 {@code null}（降级为日志）
     * @param properties  提醒配置（robot 标识）
     */
    public ClientSecretExpiryAlertSender(@Autowired(required = false) AlarmClient alarmClient,
                                         ClientSecretExpiryReminderProperties properties) {
        this.alarmClient = alarmClient;
        this.properties = properties;
    }

    /**
     * 发送「即将到期」提醒（T-N）。
     *
     * @param appId         应用ID
     * @param appName       应用名称（缺失时由调用方以 appId 兜底）
     * @param secretHint    密钥提示（明文尾 4 位）
     * @param issuedAt      签发时间
     * @param effectiveExpiresAt 有效到期（min(expires_at, issued_at+maxLifetime)）
     * @param remainingDays 剩余天数（向上取整，最小为 1）
     * @param thresholdDays 触发的阈值天数
     * @return 是否发送成功
     */
    public boolean sendExpiryReminder(String appId, String appName, String secretHint,
                                      LocalDateTime issuedAt, LocalDateTime effectiveExpiresAt,
                                      long remainingDays, int thresholdDays) {
        if (alarmClient == null) {
            log.warn("AlarmClient 未装配，密钥到期提醒降级为日志 | appId={} threshold={}", appId, thresholdDays);
            return false;
        }
        try {
            AlarmRequest request = new AlarmRequest();
            request.setTitle("[IAM] 应用客户端密钥即将到期（T-" + thresholdDays + "）");
            request.setContent("> - 应用：#{[appId]}（#{[appName]}）\n"
                    + "> - 密钥：****#{[secretHint]}\n"
                    + "> - 签发：#{[issuedAt]}\n"
                    + "> - 到期：#{[expiresAt]}（剩余 #{[remainingDays]} 天）\n------\n"
                    + "请到 管理端 → 应用详情 → 密钥管理 → 轮换密钥 处理；轮换后旧密钥有效至 "
                    + "max(原到期, 轮换+宽限)，再受最长寿命上限约束。");
            Map<String, Object> variables = Maps.newHashMap();
            variables.put("appId", appId);
            variables.put("appName", appName);
            variables.put("secretHint", secretHint);
            variables.put("issuedAt", issuedAt == null ? "-" : DATE_TIME_FORMATTER.format(issuedAt));
            variables.put("expiresAt",
                    effectiveExpiresAt == null ? "-" : DATE_TIME_FORMATTER.format(effectiveExpiresAt));
            variables.put("remainingDays", remainingDays);
            request.setVariables(variables);
            alarmClient.designatedRobotSend(properties.getRobotId(), MessageSubType.MARKDOWN, request);
            return true;
        } catch (RuntimeException exception) {
            // 发送失败只告警不抛出：任务记台账 FAILED 留待重试。
            log.warn("密钥到期提醒发送失败 | appId={} threshold={}", appId, thresholdDays, exception);
            return false;
        }
    }

    /**
     * 发送「已到期未轮换」每日汇总告警（0014 裁决 Q4：每日汇总 + 页面标红，不自动改状态）。
     *
     * @param total     已到期未轮换的 ACTIVE 密钥总数
     * @param itemLines 明细行（见 {@link #formatExpiredItem}）
     * @return 是否发送成功
     */
    public boolean sendExpiredSummary(int total, List<String> itemLines) {
        if (alarmClient == null) {
            log.warn("AlarmClient 未装配，到期未轮换汇总告警降级为日志 | count={}", total);
            return false;
        }
        try {
            AlarmRequest request = new AlarmRequest();
            request.setTitle("[IAM] 客户端密钥已到期仍未轮换（每日汇总）");
            StringBuilder content = new StringBuilder("> 到期后仍未轮换的 ACTIVE 密钥：**" + total + "** 把\n");
            for (String line : itemLines) {
                content.append("- ").append(line).append("\n");
            }
            content.append("------\n请尽快到 管理端 → 应用详情 → 密钥管理 轮换；到期后应用认证将失败。");
            request.setContent(content.toString());
            request.setVariables(Maps.newHashMap());
            alarmClient.designatedRobotSend(properties.getRobotId(), MessageSubType.MARKDOWN, request);
            return true;
        } catch (RuntimeException exception) {
            log.warn("到期未轮换汇总告警发送失败 | count={}", total, exception);
            return false;
        }
    }

    /**
     * 格式化汇总告警明细行（只含 appId/名称/密钥提示/到期/已过天数，无任何密钥材料）。
     *
     * @param appId       应用ID
     * @param appName     应用名称
     * @param secretHint  密钥提示
     * @param expiredAt   有效到期
     * @param overdueDays 已过天数（向上取整，最小为 1）
     * @return 明细行文本
     */
    public static String formatExpiredItem(String appId, String appName, String secretHint,
                                           LocalDateTime expiredAt, long overdueDays) {
        return appId + "（" + appName + "）：****" + secretHint
                + " 到期 " + (expiredAt == null ? "-" : DATE_TIME_FORMATTER.format(expiredAt))
                + "（已过 " + overdueDays + " 天）";
    }
}
