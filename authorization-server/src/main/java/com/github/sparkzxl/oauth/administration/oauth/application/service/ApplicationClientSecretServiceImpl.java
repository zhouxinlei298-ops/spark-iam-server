package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientSecretStatusStatsVO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientSecretIssueResult;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientSecretView;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationSecretDownloadResult;
import com.github.sparkzxl.oauth.administration.oauth.domain.model.ClientSecretHashes;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientSecretRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientSecret;
import com.github.sparkzxl.oauth.administration.oauth.application.port.ClientSecretLifetimePolicyPort;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import com.github.sparkzxl.oauth.administration.shared.contract.application.AppTypeEnum;
import com.github.sparkzxl.oauth.sharedkernel.oauth.OauthConstant;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 应用客户端密钥服务实现。
 *
 * <p>认证的唯一事实源是 {@code sys_application_client_secret} 的哈希行；本服务在签发、吊销后，
 * 经 {@link ApplicationClientSecretMirrorService} 把 {@code sys_application.app_secret} 的展示镜像
 * 维护成与哈希行一致（ADR-0018）。</p>
 *
 * <p>管理端内置客户端（{@code master}）的密钥明文配在部署配置里、供 BFF 登录使用，不随库轮换：
 * 生成、轮换、吊销对它一律拒绝（fail-closed），否则 BFF 仍持旧明文，管理端立即无法登录且无法通过界面恢复。
 * 判定以库中规范标识为准（入参与查库结果各判一次），大小写等别名变体同样被拒。</p>
 *
 * <p>状态机闭合：读取密钥列表与下载前顺带把已过宽限期的 RETIRING 行整理为 REVOKED；
 * 这只是整理而非安全兜底——认证侧读取可用密钥时已按到期时间过滤。</p>
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ApplicationClientSecretServiceImpl implements ApplicationClientSecretService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String ACTIVE = "ACTIVE";
    private static final String RETIRING = "RETIRING";
    private static final String REVOKED = "REVOKED";
    private static final String DOWNLOAD_FILE_PREFIX = "client-secret-";
    private static final String DOWNLOAD_FILE_SUFFIX = ".txt";
    private static final String CONTENT_LINE_SEPARATOR = "\n";

    private final ApplicationClientSecretRepository applicationClientSecretRepository;
    private final ApplicationRepository applicationRepository;
    private final CurrentTenantProvider currentTenantProvider;
    private final ApplicationClientSecretMirrorService secretMirrorService;
    private final ClientSecretLifetimePolicyPort clientSecretLifetimePolicy;

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public ApplicationClientSecretIssueResult generate(String appId, LocalDateTime expiresAt) {
        Application application = requireMutableSecretApplication(appId, "generate");
        ArgumentAssert.isTrue(applicationClientSecretRepository.listByAppId(application.getAppId()).isEmpty(),
                "应用已存在客户端密钥，请使用轮换操作");
        ApplicationClientSecretIssueResult result = issue(application, expiresAt);
        // 镜像改为新明文：详情页从此展示、下载的就是这把密钥。
        secretMirrorService.mirrorIssued(application.getId(), application.getAppId(), result.getSecret());
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public ApplicationClientSecretIssueResult rotate(String appId, LocalDateTime expiresAt) {
        Application application = requireMutableSecretApplication(appId, "rotate");
        // 轮换宽限（rotation-grace，默认 24h 可配）：旧密钥到期 = max(原到期, 轮换+宽限)，
        // 原到期更晚则保留；实际可认证再受 issued_at+maxLifetime 硬上限约束，到期即失效，不再永生。
        applicationClientSecretRepository.retireActiveByAppId(application.getAppId(), LocalDateTime.now()
                .plus(clientSecretLifetimePolicy.rotationGrace()));
        ApplicationClientSecretIssueResult result = issue(application, expiresAt);
        // 展示/下载镜像跟随新密钥（ADR-0018）：轮换后详情页复制与下载拿到的都是新密钥。
        secretMirrorService.mirrorIssued(application.getId(), application.getAppId(), result.getSecret());
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean revoke(Long id) {
        return revokeInternal(id, false);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean revoke(Long id, boolean restorePrevious) {
        return revokeInternal(id, restorePrevious);
    }

    /**
     * 吊销实现：默认只吊销。
     *
     * <p>自动回滚会把「吊销」从安全应急动作降级成「换回一把可能同样泄漏的旧密钥」，且调用方无从感知，
     * 因此回滚必须由 {@link #revoke(Long, boolean)} 显式请求。误轮换后未显式回滚也有补救路径：
     * 应用此时已无可用密钥，重新轮换一次即可签发新明文（镜像同步更新，可下载）。</p>
     *
     * @param id              主键ID
     * @param restorePrevious 是否显式回滚上一次轮换
     * @return 是否成功
     */
    private boolean revokeInternal(Long id, boolean restorePrevious) {
        ArgumentAssert.notNull(id, "密钥ID不能为空");
        ApplicationClientSecret secret = applicationClientSecretRepository.getById(id);
        ArgumentAssert.notNull(secret, "客户端密钥不存在");
        // 读出归属后、任何写入之前判定：内置客户端的密钥行一旦被吊销，BFF 持有的部署明文立即失效。
        rejectBuiltInClientSecretManagement(secret.getAppId(), "revoke");
        Application application = requireConfidentialApplication(secret.getAppId());
        if (REVOKED.equals(secret.getStatus())) {
            return true;
        }
        boolean revoked = applicationClientSecretRepository.updateById(new ApplicationClientSecret()
                .setId(secret.getId()).setStatus(REVOKED));
        if (!revoked) {
            return false;
        }
        // 只有调用方显式要求回滚、且被吊销的确实是轮换产物（ACTIVE）时，才恢复宽限内的上一把密钥。
        boolean rolledBack = restorePrevious && ACTIVE.equals(secret.getStatus())
                && rollbackRotation(secret.getAppId());
        secretMirrorService.mirrorRevoked(application.getId(), application.getAppId(),
                application.getAppSecret(), secret.getSecretHash(), rolledBack);
        return true;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public List<ApplicationClientSecretView> listByApplication(String appId) {
        Application application = requireConfidentialApplication(appId);
        // 状态机闭合：打开密钥列表时顺带把已过宽限期的过渡行整理为已吊销，让「过渡中」计数不再永久失真。
        // 这是读路径里唯一的写语句，因此本方法显式声明事务（不能靠自动提交，否则与其余写路径的边界不一致）。
        applicationClientSecretRepository.revokeExpiredRetiring(application.getAppId());
        List<ApplicationClientSecretView> views = new ArrayList<>();
        for (ApplicationClientSecret secret : applicationClientSecretRepository.listByAppId(application.getAppId())) {
            views.add(new ApplicationClientSecretView(secret.getId(), secret.getAppId(), secret.getSecretHint(),
                    secret.getStatus(), secret.getIssuedAt(), secret.getExpiresAt()));
        }
        return views;
    }

    /**
     * {@inheritDoc}
     *
     * <p>下载的是读时门控通过的当前有效密钥：镜像与哈希行不一致（存量已脱节）时拒绝下载并提示轮换，
     * 不下发任何明文。</p>
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public ApplicationSecretDownloadResult downloadCurrentSecret(String appId) {
        Application application = requireConfidentialApplication(appId);
        // 明文出口与写操作同属 fail-closed：master 的密钥由部署配置管理，能下载等于多开一条 BFF 凭证外泄通道。
        // 判定放在任何读取镜像之前，且以库中规范标识为准（与生成/轮换/吊销同源语义）。
        rejectBuiltInClientSecretManagement(application.getAppId(), "download");
        // 与密钥列表同源的到期整理（读路径里的写语句，故本方法声明事务）。
        applicationClientSecretRepository.revokeExpiredRetiring(application.getAppId());
        String secret = secretMirrorService.resolveDisplaySecret(application.getAppId(),
                application.getAppSecret()).orElse(null);
        ArgumentAssert.notNull(secret, "当前没有可下载的有效密钥明文，请轮换密钥后重新下载");
        String content = "appId=" + application.getAppId() + CONTENT_LINE_SEPARATOR
                + "clientSecret=" + secret + CONTENT_LINE_SEPARATOR;
        return new ApplicationSecretDownloadResult(downloadFileName(application.getAppId()),
                content.getBytes(StandardCharsets.UTF_8));
    }

    private ApplicationClientSecretIssueResult issue(Application application, LocalDateTime expiresAt) {
        LocalDateTime issuedAt = LocalDateTime.now();
        validateExpiry(expiresAt, issuedAt);
        String rawSecret = randomSecret();
        ApplicationClientSecret secret = new ApplicationClientSecret()
                .setTenantId(application.getTenantId())
                .setAppId(application.getAppId())
                .setSecretHash(ClientSecretHashes.sha256(rawSecret))
                .setSecretHint(rawSecret.substring(rawSecret.length() - 4))
                .setStatus(ACTIVE)
                .setIssuedAt(issuedAt)
                .setExpiresAt(expiresAt);
        applicationClientSecretRepository.save(secret);
        return new ApplicationClientSecretIssueResult(secret.getId(), secret.getAppId(), rawSecret,
                secret.getSecretHint(), secret.getExpiresAt());
    }

    /**
     * 回滚一次误轮换：只恢复签发时间最新的那一条宽限期内 RETIRING 密钥。
     *
     * <p>恢复的上一把密钥明文在轮换时已被替换、不可再得，镜像随后由镜像服务清空；
     * 到期时间保持退役时写入的宽限截止（既有行为，不擅自延长或缩短有效期）。</p>
     *
     * @param appId 应用ID
     * @return 是否确有密钥被恢复；没有可恢复的密钥，或并发下该行已不可恢复时为 false
     */
    private boolean rollbackRotation(String appId) {
        ApplicationClientSecret candidate = applicationClientSecretRepository.findLatestRetiringByAppId(appId);
        return candidate != null && applicationClientSecretRepository.restoreRetiring(candidate.getId());
    }

    /**
     * 拒绝通过管理面变更内置客户端（{@code master}）的密钥：生成、轮换、吊销共用。
     *
     * <p>必须发生在任何写入之前。{@code master} 是管理端（BFF）的登录凭证，明文配在部署配置里且不随库轮换：
     * 一旦在此签发或吊销，BFF 仍持旧明文，管理端立即无法登录，且无法通过界面恢复。</p>
     *
     * @param appId     应用ID
     * @param operation 被拒绝的操作名，仅用于日志
     */
    private void rejectBuiltInClientSecretManagement(String appId, String operation) {
        boolean builtInManagementClient = OauthConstant.APP_ID_MASTER.equals(appId);
        if (builtInManagementClient) {
            // 安全拒绝至少 WARN：只记录应用标识与操作类型，不记录任何密钥材料。
            log.warn("拒绝通过管理面变更内置客户端密钥 | appId={} operation={}", appId, operation);
        }
        ArgumentAssert.isFalse(builtInManagementClient,
                "master 为管理端内置客户端，密钥由部署配置管理，不允许在此操作");
    }

    /**
     * 供生成、轮换使用的应用读取：内置客户端在读取前后各判定一次，且都先于任何写入。
     *
     * <p>只比对入参不够：MySQL 列排序规则大小写不敏感，入参 {@code Master} 照样能按应用标识查到 master。
     * 因此读完后再以库中的规范标识判定一次，别名、大小写与尾随空白变体都无法绕过。</p>
     *
     * @param appId     应用ID（请求原值）
     * @param operation 被拒绝的操作名，仅用于日志
     * @return 可变更密钥的服务端应用
     */
    private Application requireMutableSecretApplication(String appId, String operation) {
        rejectBuiltInClientSecretManagement(appId, operation);
        Application application = requireConfidentialApplication(appId);
        rejectBuiltInClientSecretManagement(application.getAppId(), operation);
        return application;
    }

    private String downloadFileName(String appId) {
        // appId 会进入响应头：白名单收敛为 URL/文件名安全字符，杜绝头部注入（合法应用标识本就只含小写字母、数字与连字符）。
        return DOWNLOAD_FILE_PREFIX + appId.replaceAll("[^A-Za-z0-9._-]", "_") + DOWNLOAD_FILE_SUFFIX;
    }

    private Application requireConfidentialApplication(String appId) {
        ArgumentAssert.notBlank(appId, "应用ID不能为空");
        Application application = applicationRepository.getByAppId(appId);
        ArgumentAssert.notNull(application, "应用不存在");
        ArgumentAssert.notBlank(application.getTenantId(), "应用租户不能为空");
        ArgumentAssert.isTrue(AppTypeEnum.SERVER.getCode().equalsIgnoreCase(application.getAppType()),
                "仅服务端应用可以管理客户端密钥");
        String requestTenantId = currentTenantProvider.currentTenantId();
        ArgumentAssert.isTrue(StringUtils.isBlank(requestTenantId)
                        || StringUtils.equals(requestTenantId, application.getTenantId()),
                "无权操作其他租户的应用密钥");
        return application;
    }

    void validateExpiry(LocalDateTime expiresAt, LocalDateTime issuedAt) {
        ArgumentAssert.notNull(expiresAt, "到期时间不能为空");
        ArgumentAssert.isTrue(expiresAt.isAfter(issuedAt), "密钥到期时间必须晚于当前时间");
        Duration maxLifetime = clientSecretLifetimePolicy.maxLifetime();
        ArgumentAssert.isTrue(maxLifetime != null && !maxLifetime.isZero() && !maxLifetime.isNegative(),
                "客户端密钥最长有效期配置无效");
        ArgumentAssert.isTrue(!expiresAt.isAfter(issuedAt.plus(maxLifetime)),
                "密钥到期时间不能超过最长有效期 " + maxLifetime.toDays() + " 天");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ApplicationClientSecretStatusStatsVO getStatusStats(Duration expiringWindow) {
        ArgumentAssert.isTrue(expiringWindow != null && !expiringWindow.isNegative(), "临近到期窗口不能为负数");
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expiringDeadline = now.plus(expiringWindow);
        long expiring = 0;
        long expired = 0;
        // 只取判断到期所需的两列：不读取密钥哈希，也不加载与统计无关的字段
        List<ApplicationClientSecret> secrets = applicationClientSecretRepository.list(new LambdaQueryWrapper<ApplicationClientSecret>()
                .select(ApplicationClientSecret::getIssuedAt, ApplicationClientSecret::getExpiresAt)
                .eq(ApplicationClientSecret::getStatus, ACTIVE));
        for (ApplicationClientSecret secret : secrets) {
            LocalDateTime effectiveExpiry = clientSecretLifetimePolicy.effectiveExpiry(secret.getIssuedAt(), secret.getExpiresAt());
            if (effectiveExpiry == null) {
                continue;
            }
            if (!effectiveExpiry.isAfter(now)) {
                expired++;
            } else if (!effectiveExpiry.isAfter(expiringDeadline)) {
                expiring++;
            }
        }
        return new ApplicationClientSecretStatusStatsVO((long) secrets.size(), expiring, expired);
    }

    private String randomSecret() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
