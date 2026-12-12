package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationVO;
import java.util.List;
import java.util.Optional;

/**
 * 应用客户端密钥明文镜像服务（ADR-0018）。
 *
 * <p>{@code sys_application.app_secret} 是「当前 ACTIVE 客户端密钥的明文镜像」，只服务详情页展示与附件下载，
 * 不参与认证；认证的唯一事实源仍是 {@code sys_application_client_secret.secret_hash}。
 * 本服务负责两件事：在密钥签发、吊销后把镜像维护成与哈希行一致（写时维护），以及在详情与下载这两个
 * 明文出口输出前校验「镜像的哈希确实命中一条有效密钥行」（读时门控，不一致一律不下发）。
 * 分页与列表不下发密钥，不经过这里。</p>
 *
 * <p>入参只用标识、明文与哈希值，不接触密钥实体：调用方（密钥用例）持有实体并负责判定「哪一行被吊销、
 * 是否发生回滚」，本服务只维护镜像这一件事。</p>
 *
 * @author zhouxinlei
 * @since 2026-12-09
 */
public interface ApplicationClientSecretMirrorService {

    /**
     * 签发（生成或轮换）后同步镜像：镜像改为新明文。
     *
     * @param applicationId 应用主键
     * @param appId         应用ID
     * @param issuedSecret  本次签发的新明文
     */
    void mirrorIssued(Long applicationId, String appId, String issuedSecret);

    /**
     * 吊销后同步镜像，由哈希关系驱动：被吊销的若是镜像指向的密钥，或发生了回滚，则清空镜像。
     *
     * <p>回滚恢复的是上一把密钥，它的明文在轮换时已被替换、不可再得，因此镜像只能清空
     * （绝不保留已吊销的新密钥明文）；详情页与下载会提示轮换后重新获取。</p>
     *
     * @param applicationId 应用主键
     * @param appId         应用ID
     * @param currentSecret 当前镜像明文
     * @param revokedHash   被吊销行的密钥哈希
     * @param rolledBack    本次吊销是否触发了轮换回滚
     */
    void mirrorRevoked(Long applicationId, String appId, String currentSecret, String revokedHash,
                       boolean rolledBack);

    /**
     * 读时门控（单应用）：镜像的哈希命中一条 ACTIVE 且未过期的密钥行时才返回明文。
     *
     * @param appId          应用ID
     * @param mirroredSecret 镜像明文
     * @return 可下发的当前有效密钥明文；不一致或为空时为空
     */
    Optional<String> resolveDisplaySecret(String appId, String mirroredSecret);

    /**
     * 读时门控（批量）：逐条校验并把不一致的 {@code appSecret} 置空；按应用标识一次取齐哈希行，不逐行查询。
     *
     * <p>当前只有详情出口（单条）调用；分页与列表已改为直接剥离 {@code appSecret}，不再经过门控。</p>
     *
     * @param targets 待输出的应用视图；为空或全部不带密钥时不发起查询
     */
    void applyDisplayGate(List<ApplicationVO> targets);
}
