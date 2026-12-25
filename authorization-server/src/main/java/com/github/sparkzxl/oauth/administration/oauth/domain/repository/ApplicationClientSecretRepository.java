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
     * 应用当前「ACTIVE 且未到期」密钥行的哈希集合（展示出口读时门控用的投影，ADR-0018）。
     *
     * <p>只返回比对所需的哈希，调用方不必接触密钥实体；过渡中与已吊销的行不算当前有效密钥。</p>
     *
     * @param appId 应用ID
     * @return 哈希集合；应用ID为空或没有可用行时为空集
     */
    java.util.Set<String> listActiveHashesByAppId(String appId);

    /**
     * 批量版 {@link #listActiveHashesByAppId(String)}：按应用标识一次取齐，供读时门控逐行比对，避免逐行查询。
     *
     * @param appIds 应用ID集合；为空时返回空映射
     * @return 应用ID到其有效哈希集合的映射；没有可用行的应用不出现在映射中
     */
    java.util.Map<String, java.util.Set<String>> mapActiveHashesByAppIds(java.util.Collection<String> appIds);

    /**
     * 查询 Usable 应用 ID 协议列表。
     *
     * <p>可用口径：状态为 ACTIVE / RETIRING、未到 expires_at，且自 issued_at 起未超过
     * 服务端配置的最长寿命（实现按 {@code now - maxLifetime} 计算签发时间下限）。</p>
     *
     * @param appId 应用ID
     * @param now   当前时间
     * @return 结果列表，无匹配记录时为空
     */
    List<ApplicationClientSecret> listUsableByAppIdForProtocol(String appId, LocalDateTime now);

    /**
     * 到期提醒扫描（0014）：全部 ACTIVE 且未超过最长寿命的密钥行。
     *
     * <p>签发时间下限按 {@code now - maxLifetime} 计算，与认证读取侧同口径：
     * 超过最长寿命的行已不可认证，不再提醒（其到期交给每日汇总告警口径处理）。</p>
     *
     * @param now 当前时间
     * @return 结果列表，无匹配记录时为空
     */
    List<ApplicationClientSecret> listActiveForExpiryScan(LocalDateTime now);

    /**
     * 将应用全部 ACTIVE 密钥置为 RETIRING 并保底宽限截止时间（051 M3）。
     *
     * @param appId         应用ID
     * @param graceDeadline 宽限截止时间（now+24h）；原 expires_at 较晚者保留原值，NULL 必填宽限截止
     * @return 是否有行被更新
     */
    boolean retireActiveByAppId(String appId, java.time.LocalDateTime graceDeadline);

    /**
     * 轮换回滚候选（ADR-0018）：应用内仍处宽限期内、签发时间最新的那一条 RETIRING 密钥。
     *
     * <p>只取一条：多次轮换后同应用可能有多条宽限内的 RETIRING，回滚只应复活「上一次轮换被替换的那一条」，
     * 把更早的密钥一并恢复会无谓扩大有效凭证面。并列时以主键倒序保证结果确定。</p>
     *
     * @param appId 应用ID
     * @return 候选行；没有宽限期内的 RETIRING 行时返回 {@code null}
     */
    ApplicationClientSecret findLatestRetiringByAppId(String appId);

    /**
     * 轮换回滚（ADR-0018）：把指定、仍在宽限期内的 RETIRING 行恢复为 ACTIVE。
     *
     * <p>条件更新（主键 + 状态仍为 RETIRING + 仍在宽限期内）：并发下已被吊销或宽限已过的行不会被复活。
     * 到期时间保持退役时写入的宽限截止，不擅自延长或缩短有效期。</p>
     *
     * @param id 密钥主键
     * @return 是否有行被恢复
     */
    boolean restoreRetiring(Long id);

    /**
     * 整理已过宽限期的过渡密钥（ADR-0018 状态机闭合）：把该应用「仍为 RETIRING 且已到期」的行置为 REVOKED。
     *
     * <p>只影响同时满足状态与到期条件的行：宽限内的行不动，ACTIVE / REVOKED 行不动；
     * 与并发吊销、回滚互斥，不会复活或误伤任何密钥。认证侧已按到期时间过滤，因此这是整理而非安全兜底。</p>
     *
     * @param appId 应用ID
     * @return 被整理的行数；应用ID为空时为 0 且不访问数据库
     */
    int revokeExpiredRetiring(String appId);
}
