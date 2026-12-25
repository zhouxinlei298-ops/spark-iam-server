package com.github.sparkzxl.oauth.administration.oauth.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.time.LocalDateTime;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ClientSecretExpiryNotice;

/**
 * <p>
 * 客户端密钥到期提醒台账 仓储类（0014 到期治理）
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-12-24
 */
public interface ClientSecretExpiryNoticeRepository extends IService<ClientSecretExpiryNotice> {

    /**
     * 占位插入待发送记录：唯一键 (secret_id, threshold_days, expiry_snapshot) 兜底，
     * 冲突（已占位/已发送）时返回 false，实现「同一密钥同一阈值同一到期快照只发一次」。
     *
     * @param notice 待插入的 PENDING 记录（必须带全部唯一键字段与审计字段）
     * @return 是否插入成功；false 表示已有同键记录
     */
    boolean tryInsertPending(ClientSecretExpiryNotice notice);

    /**
     * 是否已成功发送过该（密钥, 阈值, 到期快照）的提醒。
     *
     * @param secretId       密钥行ID
     * @param thresholdDays  阈值天数
     * @param expirySnapshot 有效到期快照
     * @return 已发送（SENT）为 true；未占位或占位未成功均为 false
     */
    boolean hasSentNotice(Long secretId, Integer thresholdDays, LocalDateTime expirySnapshot);

    /**
     * 读取既有占位记录（可能为 PENDING/FAILED），供失败重试判定尝试次数。
     *
     * @param secretId       密钥行ID
     * @param thresholdDays  阈值天数
     * @param expirySnapshot 有效到期快照
     * @return 既有记录；未占位时为 {@code null}
     */
    ClientSecretExpiryNotice getBySecretAndThreshold(Long secretId, Integer thresholdDays,
                                                     LocalDateTime expirySnapshot);

    /**
     * 发送成功收尾：状态置 SENT、尝试次数加一并记录发送时间。
     *
     * @param id         台账主键
     * @param notifiedAt 发送成功时间
     * @param now        当前时间
     * @return 是否更新成功
     */
    boolean markSent(Long id, LocalDateTime notifiedAt, LocalDateTime now);

    /**
     * 发送失败收尾：状态置 FAILED、尝试次数加一，留待下一轮在尝试上限内重试。
     *
     * @param id  台账主键
     * @param now 当前时间
     * @return 是否更新成功
     */
    boolean markFailed(Long id, LocalDateTime now);
}
