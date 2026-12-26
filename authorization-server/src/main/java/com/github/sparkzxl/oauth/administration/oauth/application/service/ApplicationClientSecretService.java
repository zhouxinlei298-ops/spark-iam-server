package com.github.sparkzxl.oauth.administration.oauth.application.service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientSecretStatusStatsVO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientSecretIssueResult;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientSecretView;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationSecretDownloadResult;

/**
 * 应用客户端密钥服务。
 *
 * <p>生成、轮换、吊销、下载明文对管理端内置客户端（{@code master}）一律拒绝：它的密钥明文由部署配置管理、
 * 供 BFF 登录使用，不随库轮换（ADR-0018）。{@code master} 的明文若可经管理面导出，等于给 BFF 登录凭证开了
 * 第二条外泄通道，因此下载与写操作同属 fail-closed 范围。仅查看密钥元数据（列表）不受此限。</p>
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
public interface ApplicationClientSecretService {

    /**
     * 生成。
     *
     * @param appId     应用ID
     * @param expiresAt 过期时间参数
     * @return 处理结果
     */
    ApplicationClientSecretIssueResult generate(String appId, LocalDateTime expiresAt);

    /**
     * 轮换。
     *
     * @param appId     应用ID
     * @param expiresAt 过期时间参数
     * @return 处理结果
     */
    ApplicationClientSecretIssueResult rotate(String appId, LocalDateTime expiresAt);

    /**
     * 撤销（安全默认：只吊销，不复活任何宽限期内的旧密钥）。
     *
     * <p>吊销是密钥泄漏应急动作。若此处静默恢复宽限期内最新的 RETIRING 行，调用方以为「该凭证已禁用」，
     * 实际却换回了一把可能同样泄漏的旧密钥，安全语义被悄悄降级。误轮换需要回滚时，改用
     * {@link #revoke(Long, boolean)} 并显式传 {@code true}。</p>
     *
     * @param id 主键ID
     * @return 是否成功
     */
    boolean revoke(Long id);

    /**
     * 撤销；{@code restorePrevious} 为 {@code true} 时，若吊销的是轮换产物（ACTIVE），
     * 一并恢复宽限期内签发时间最新的那一条 RETIRING 密钥（显式回滚误轮换）。
     *
     * <p>恢复的上一把明文在轮换时已被替换、不可再得，镜像随之清空；到期时间保持退役时写入的宽限截止。</p>
     *
     * @param id              主键ID
     * @param restorePrevious 是否显式回滚上一次轮换
     * @return 是否成功
     */
    boolean revoke(Long id, boolean restorePrevious);

    /**
     * 查询应用列表；读取前顺带把已过宽限期的过渡密钥整理为已吊销（状态机闭合，ADR-0018）。
     *
     * @param appId 应用ID
     * @return 结果列表，无匹配记录时为空
     */
    List<ApplicationClientSecretView> listByApplication(String appId);

    /**
     * 下载应用当前有效客户端密钥（ADR-0018）：仅服务端应用，且镜像必须与有效哈希行一致；
     * 读取前与 {@link #listByApplication(String)} 同源，顺带整理已过宽限期的过渡密钥。
     *
     * @param appId 应用ID
     * @return 附件文件名与两行文本内容（appId、clientSecret）
     */
    ApplicationSecretDownloadResult downloadCurrentSecret(String appId);

    /**
     * 统计当前租户生效中（{@code ACTIVE}）客户端密钥的到期状态。
     *
     * <p>到期口径与到期提醒任务一致，见 {@code ClientSecretLifetimePolicyPort#effectiveExpiry}；
     * 轮换宽限期内的 {@code RETIRING} 密钥不参与统计。只读取签发与到期时间，不读取密钥哈希。</p>
     *
     * @param expiringWindow 临近到期窗口；有效到期不晚于「当前时间 + 该窗口」的密钥计为临近到期
     * @return 状态统计
     */
    ApplicationClientSecretStatusStatsVO getStatusStats(Duration expiringWindow);
}
