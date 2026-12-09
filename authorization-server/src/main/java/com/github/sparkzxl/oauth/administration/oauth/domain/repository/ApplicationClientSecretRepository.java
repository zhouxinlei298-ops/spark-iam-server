package com.github.sparkzxl.oauth.administration.oauth.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.time.LocalDateTime;
import java.util.List;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientSecret;

/**
 * <p>
 * 应用客户端密钥轮换配置 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
public interface ApplicationClientSecretRepository extends IService<ApplicationClientSecret> {

    /**
     * 列表（按应用ID）。
     *
     * @param appId 应用ID
     * @return 结果列表，无匹配记录时为空
     */
    List<ApplicationClientSecret> listByAppId(String appId);

    /**
     * 查询Usable应用ID协议列表。
     *
     * @param appId 应用ID
     * @param now   now参数
     * @return 结果列表，无匹配记录时为空
     */
    List<ApplicationClientSecret> listUsableByAppIdForProtocol(String appId, LocalDateTime now);

    /**
     * 将应用全部 ACTIVE 密钥置为 RETIRING 并保底宽限截止时间（051 M3）。
     *
     * @param appId         应用ID
     * @param graceDeadline 宽限截止时间（now+24h）；原 expires_at 较晚者保留原值，NULL 必填宽限截止
     * @return 是否有行被更新
     */
    boolean retireActiveByAppId(String appId, java.time.LocalDateTime graceDeadline);

    /**
     * 轮换回滚（2026-12-08 演练实证缺口）：将应用内仍处宽限期内的 RETIRING 密钥恢复为 ACTIVE。
     * 「误轮换 → 吊销新密钥」时由 revoke 调用，否则旧密钥宽限截止后失效且新密钥已吊销，应用将无可用密钥。
     *
     * @param appId 应用ID
     * @return 是否有行被恢复
     */
    boolean restoreRetiringByAppId(String appId);
}
