package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.github.sparkzxl.core.support.ArgumentException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientSecretStatusStatsVO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientSecretIssueResult;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationSecretDownloadResult;
import com.github.sparkzxl.oauth.administration.oauth.domain.model.ClientSecretHashes;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientSecretRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientSecret;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.config.ClientSecretLifetimeProperties;
import com.github.sparkzxl.oauth.administration.shared.contract.application.AppTypeEnum;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestContextCurrentTenantProvider;
import com.github.sparkzxl.oauth.sharedkernel.oauth.OauthConstant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 应用客户端密钥服务实现测试：签发同步镜像、轮换回滚与吊销、当前密钥下载（ADR-0018）；
 * 内置客户端（master）的密钥变更必须被拒绝且零写入；过渡密钥到期整理只挂在读路径。
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
@ExtendWith(MockitoExtension.class)
class ApplicationClientSecretServiceImplTest {

    private static final String OLD_SECRET = "old-secret-plaintext";
    private static final String CURRENT_SECRET = "current-secret-plaintext";
    private static final String ROTATED_SECRET = "rotated-secret-plaintext";

    @Mock
    private ApplicationClientSecretRepository applicationClientSecretRepository;
    @Mock
    private ApplicationRepository applicationRepository;
    @Mock
    private ApplicationClientSecretMirrorService secretMirrorService;

    private ApplicationClientSecretServiceImpl service;
    private ClientSecretLifetimeProperties lifetimeProperties;

    /** 只取指定列的查询在构造时就要解析实体的列映射，纯单元测试里需要先登记表信息。 */
    @BeforeAll
    static void initTableMetadata() {
        TableInfoHelper.initTableInfo(
                new org.apache.ibatis.builder.MapperBuilderAssistant(new MybatisConfiguration(), ""), ApplicationClientSecret.class);
    }

    @BeforeEach
    void setUp() {
        lifetimeProperties = new ClientSecretLifetimeProperties();
        service = new ApplicationClientSecretServiceImpl(applicationClientSecretRepository, applicationRepository,
                new RequestContextCurrentTenantProvider(), secretMirrorService, lifetimeProperties);
        lenient().when(applicationRepository.getByAppId("server-app")).thenReturn(serverApplication());
        lenient().when(applicationClientSecretRepository.save(any(ApplicationClientSecret.class)))
                .thenAnswer(invocation -> {
                    invocation.<ApplicationClientSecret>getArgument(0).setId(81L);
                    return true;
                });
    }

    @Test
    void generateStoresOnlyAHashAndMirrorsTheIssuedSecret() {
        when(applicationClientSecretRepository.listByAppId("server-app")).thenReturn(Collections.emptyList());

        ApplicationClientSecretIssueResult result = service.generate("server-app", LocalDateTime.now().plusDays(1));

        ArgumentCaptor<ApplicationClientSecret> captor = ArgumentCaptor.forClass(ApplicationClientSecret.class);
        verify(applicationClientSecretRepository).save(captor.capture());
        ApplicationClientSecret saved = captor.getValue();
        assertEquals("ACTIVE", saved.getStatus());
        assertEquals(ClientSecretHashes.sha256(result.getSecret()), saved.getSecretHash());
        assertNotEquals(result.getSecret(), saved.getSecretHash());
        assertEquals(result.getSecret().substring(result.getSecret().length() - 4), saved.getSecretHint());
        assertEquals(81L, result.getId());
        // 详情页复制与下载从此拿到的是这把密钥。
        verify(secretMirrorService, times(1)).mirrorIssued(eq(1L), eq("server-app"), eq(result.getSecret()));
        verify(applicationRepository, times(1)).getByAppId("server-app");
    }

    @Test
    void rotateRetiresTheActiveSecretThenMirrorsTheReplacement() {
        ApplicationClientSecretIssueResult result = service.rotate("server-app", LocalDateTime.now().plusDays(1));

        InOrder order = inOrder(applicationClientSecretRepository);
        ArgumentCaptor<java.time.LocalDateTime> deadline = ArgumentCaptor.forClass(java.time.LocalDateTime.class);
        order.verify(applicationClientSecretRepository)
                .retireActiveByAppId(eq("server-app"), deadline.capture());
        // 051 M3：宽限截止 = now+24h（允许时钟秒级漂移）。
        assertThat(deadline.getValue())
                .isAfter(java.time.LocalDateTime.now().plusHours(23))
                .isBefore(java.time.LocalDateTime.now().plusHours(25));
        order.verify(applicationClientSecretRepository, times(1)).save(any(ApplicationClientSecret.class));
        // 轮换后展示/下载镜像跟随新密钥：修复「详情页复制到的是已失效旧密钥」。
        verify(secretMirrorService, times(1)).mirrorIssued(eq(1L), eq("server-app"), eq(result.getSecret()));
        // 轮换不再需要预读旧行（不暂存旧明文），整个用例只读一次应用。
        verify(applicationClientSecretRepository, never()).listByAppId(anyString());
        verify(applicationRepository, times(1)).getByAppId("server-app");
    }

    @Test
    void rotateHonoursConfiguredRotationGrace() {
        // 轮换宽限可配（0014 P1）：宽限只决定旧密钥到期下限，max(原到期, 轮换+宽限) 语义不变。
        lifetimeProperties.setRotationGrace(Duration.ofDays(7));

        service.rotate("server-app", LocalDateTime.now().plusDays(1));

        ArgumentCaptor<java.time.LocalDateTime> deadline = ArgumentCaptor.forClass(java.time.LocalDateTime.class);
        verify(applicationClientSecretRepository).retireActiveByAppId(eq("server-app"), deadline.capture());
        assertThat(deadline.getValue())
                .isAfter(java.time.LocalDateTime.now().plusDays(6))
                .isBefore(java.time.LocalDateTime.now().plusDays(8));
    }

    @Test
    void rejectsClientSecretManagementForPublicApplications() {
        when(applicationRepository.getByAppId("public-app"))
                .thenReturn(new Application().setAppId("public-app").setTenantId("tenant-a")
                        .setAppType("pc"));

        assertThrows(ArgumentException.class, () -> service.generate("public-app", null));
        verify(secretMirrorService, never()).mirrorIssued(anyLong(), anyString(), anyString());
    }

    @Test
    void revokeChangesTheStatusAndReportsNoRollbackWhenNoPredecessorIsLeft() {
        when(applicationClientSecretRepository.getById(82L))
                .thenReturn(secretRow(82L, "ACTIVE", CURRENT_SECRET, null));
        when(applicationClientSecretRepository.updateById(any(ApplicationClientSecret.class))).thenReturn(true);

        assertTrue(service.revoke(82L));

        ArgumentCaptor<ApplicationClientSecret> captor = ArgumentCaptor.forClass(ApplicationClientSecret.class);
        verify(applicationClientSecretRepository, times(1)).updateById(captor.capture());
        assertEquals(82L, captor.getValue().getId());
        assertEquals("REVOKED", captor.getValue().getStatus());
        verify(secretMirrorService, times(1)).mirrorRevoked(eq(1L), eq("server-app"), eq(OLD_SECRET),
                eq(ClientSecretHashes.sha256(CURRENT_SECRET)), eq(false));
        verify(applicationRepository, times(1)).getByAppId("server-app");
    }

    @Test
    void rejectsASecretThatWouldAlreadyBeExpired() {
        when(applicationClientSecretRepository.listByAppId("server-app")).thenReturn(Collections.emptyList());

        assertThrows(ArgumentException.class,
                () -> service.generate("server-app", LocalDateTime.now().minusSeconds(1)));

        verify(applicationClientSecretRepository, never()).save(any(ApplicationClientSecret.class));
        verify(secretMirrorService, never()).mirrorIssued(anyLong(), anyString(), anyString());
    }

    @Test
    void rejectsAMissingExpiry() {
        when(applicationClientSecretRepository.listByAppId("server-app")).thenReturn(Collections.emptyList());

        ArgumentException failure = assertThrows(ArgumentException.class,
                () -> service.generate("server-app", null));

        assertThat(failure.getMessage()).contains("到期时间不能为空");
        verify(applicationClientSecretRepository, never()).save(any(ApplicationClientSecret.class));
        verify(secretMirrorService, never()).mirrorIssued(anyLong(), anyString(), anyString());
    }

    @Test
    void rejectsAnExpiryBeyondTheConfiguredMaxLifetime() {
        when(applicationClientSecretRepository.listByAppId("server-app")).thenReturn(Collections.emptyList());

        ArgumentException failure = assertThrows(ArgumentException.class,
                () -> service.generate("server-app", LocalDateTime.now().plusDays(181)));

        assertThat(failure.getMessage()).contains("最长有效期").contains("180");
        verify(applicationClientSecretRepository, never()).save(any(ApplicationClientSecret.class));
        verify(secretMirrorService, never()).mirrorIssued(anyLong(), anyString(), anyString());
    }

    @Test
    void honoursTheConfiguredMaxLifetime() {
        lifetimeProperties.setMaxLifetime(Duration.ofDays(30));
        when(applicationClientSecretRepository.listByAppId("server-app")).thenReturn(Collections.emptyList());

        assertThrows(ArgumentException.class,
                () -> service.generate("server-app", LocalDateTime.now().plusDays(31)));

        verify(applicationClientSecretRepository, never()).save(any(ApplicationClientSecret.class));
    }

    @Test
    void expiryBoundariesAreStrictAtIssuedAtAndInclusiveAtMaxLifetime() {
        LocalDateTime issuedAt = LocalDateTime.of(2026, 12, 24, 17, 25, 0);

        service.validateExpiry(issuedAt.plusDays(180), issuedAt);
        service.validateExpiry(issuedAt.plusNanos(1), issuedAt);

        ArgumentException beyond = assertThrows(ArgumentException.class,
                () -> service.validateExpiry(issuedAt.plusDays(180).plusNanos(1), issuedAt));
        assertThat(beyond.getMessage()).contains("最长有效期");

        assertThrows(ArgumentException.class, () -> service.validateExpiry(issuedAt, issuedAt));
        assertThrows(ArgumentException.class, () -> service.validateExpiry(issuedAt.minusNanos(1), issuedAt));
    }

    @Test
    void configuredMaxLifetimeMovesTheBoundaryExactly() {
        lifetimeProperties.setMaxLifetime(Duration.ofDays(30));
        LocalDateTime issuedAt = LocalDateTime.of(2026, 12, 24, 17, 25, 0);

        service.validateExpiry(issuedAt.plusDays(30), issuedAt);
        assertThrows(ArgumentException.class,
                () -> service.validateExpiry(issuedAt.plusDays(30).plusNanos(1), issuedAt));
    }

    @Test
    void revokingARotationProductDoesNotRestoreThePredecessorByDefault() {
        // 安全默认：吊销是密钥泄漏应急动作。若静默恢复宽限内的旧密钥，调用方以为「该凭证已禁用」，
        // 实际却换回一把可能同样泄漏的旧凭证——这是不可接受的语义降级。
        when(applicationClientSecretRepository.getById(83L))
                .thenReturn(secretRow(83L, "ACTIVE", ROTATED_SECRET, null));
        when(applicationClientSecretRepository.updateById(any(ApplicationClientSecret.class))).thenReturn(true);

        assertTrue(service.revoke(83L));

        verify(applicationClientSecretRepository, never()).findLatestRetiringByAppId(anyString());
        verify(applicationClientSecretRepository, never()).restoreRetiring(anyLong());
        verify(secretMirrorService, times(1)).mirrorRevoked(eq(1L), eq("server-app"), eq(OLD_SECRET),
                eq(ClientSecretHashes.sha256(ROTATED_SECRET)), eq(false));
    }

    @Test
    void revokingARotationProductWithExplicitRollbackRestoresTheLatestRetiringPredecessor() {
        // 显式回滚（误轮换补救）：只有调用方明确要求时才恢复宽限内的上一把密钥。
        ApplicationClientSecret predecessor = secretRow(70L, "RETIRING", OLD_SECRET,
                LocalDateTime.now().plusHours(20));
        when(applicationClientSecretRepository.getById(83L))
                .thenReturn(secretRow(83L, "ACTIVE", ROTATED_SECRET, null));
        when(applicationClientSecretRepository.updateById(any(ApplicationClientSecret.class))).thenReturn(true);
        when(applicationClientSecretRepository.findLatestRetiringByAppId("server-app")).thenReturn(predecessor);
        when(applicationClientSecretRepository.restoreRetiring(70L)).thenReturn(true);

        assertTrue(service.revoke(83L, true));

        verify(applicationClientSecretRepository, times(1)).restoreRetiring(70L);
        // 上一把密钥的明文在轮换时已被替换、不可再得：镜像按「已回滚」交由镜像服务清空。
        verify(secretMirrorService, times(1)).mirrorRevoked(eq(1L), eq("server-app"), eq(OLD_SECRET),
                eq(ClientSecretHashes.sha256(ROTATED_SECRET)), eq(true));
    }

    @Test
    void rollbackIsReportedAsMissingWhenTheCandidateIsNoLongerRestorable() {
        // 并发下候选行已被吊销或宽限已过：条件更新影响 0 行，镜像按「无回滚」处理。
        when(applicationClientSecretRepository.getById(83L))
                .thenReturn(secretRow(83L, "ACTIVE", ROTATED_SECRET, null));
        when(applicationClientSecretRepository.updateById(any(ApplicationClientSecret.class))).thenReturn(true);
        when(applicationClientSecretRepository.findLatestRetiringByAppId("server-app"))
                .thenReturn(secretRow(70L, "RETIRING", OLD_SECRET, LocalDateTime.now().plusHours(20)));
        when(applicationClientSecretRepository.restoreRetiring(70L)).thenReturn(false);

        assertTrue(service.revoke(83L, true));

        verify(secretMirrorService, times(1)).mirrorRevoked(eq(1L), eq("server-app"), eq(OLD_SECRET),
                eq(ClientSecretHashes.sha256(ROTATED_SECRET)), eq(false));
    }

    @Test
    void revokingAnAlreadyRevokedSecretDoesNotTriggerTheRollback() {
        when(applicationClientSecretRepository.getById(84L))
                .thenReturn(secretRow(84L, "REVOKED", ROTATED_SECRET, null));

        assertTrue(service.revoke(84L));

        verify(applicationClientSecretRepository, never()).updateById(any(ApplicationClientSecret.class));
        verify(applicationClientSecretRepository, never()).findLatestRetiringByAppId(anyString());
        verify(secretMirrorService, never()).mirrorRevoked(anyLong(), anyString(), anyString(), anyString(),
                org.mockito.ArgumentMatchers.anyBoolean());
    }

    @Test
    void revokingARetiringSecretNeverRollsBack() {
        // 吊销的是过渡中的旧密钥：应用仍有当前密钥，不触发回滚；镜像由镜像服务按哈希关系判定。
        when(applicationClientSecretRepository.getById(70L))
                .thenReturn(secretRow(70L, "RETIRING", OLD_SECRET, LocalDateTime.now().plusHours(20)));
        when(applicationClientSecretRepository.updateById(any(ApplicationClientSecret.class))).thenReturn(true);

        assertTrue(service.revoke(70L));

        verify(applicationClientSecretRepository, never()).findLatestRetiringByAppId(anyString());
        verify(secretMirrorService, times(1)).mirrorRevoked(eq(1L), eq("server-app"), eq(OLD_SECRET),
                eq(ClientSecretHashes.sha256(OLD_SECRET)), eq(false));
    }

    @Test
    void downloadReturnsTheCurrentEffectiveSecretAsTwoLines() {
        when(secretMirrorService.resolveDisplaySecret(anyString(), any())).thenReturn(Optional.of(CURRENT_SECRET));

        ApplicationSecretDownloadResult result = service.downloadCurrentSecret("server-app");

        assertEquals("client-secret-server-app.txt", result.getFileName());
        assertEquals("appId=server-app\nclientSecret=" + CURRENT_SECRET + "\n",
                new String(result.getContent(), StandardCharsets.UTF_8));
        verify(secretMirrorService, times(1)).resolveDisplaySecret("server-app", OLD_SECRET);
        verify(applicationRepository, times(1)).getByAppId("server-app");
    }

    @Test
    void downloadRefusesToHandOutASecretWhenTheMirrorIsNotTrustworthy() {
        // 存量已脱节、刚回滚（明文不可得）等情况：拒绝下载并提示轮换，不下发任何明文。
        when(secretMirrorService.resolveDisplaySecret(anyString(), any())).thenReturn(Optional.empty());

        ArgumentException failure = assertThrows(ArgumentException.class,
                () -> service.downloadCurrentSecret("server-app"));

        assertThat(failure.getMessage()).contains("轮换");
    }

    @Test
    void downloadRestrictsTheFileNameToHeaderSafeCharacters() {
        when(applicationRepository.getByAppId("bad/app\r\nname"))
                .thenReturn(new Application().setAppId("bad/app\r\nname").setTenantId("tenant-a")
                        .setAppType(AppTypeEnum.SERVER.getCode()));
        when(secretMirrorService.resolveDisplaySecret(anyString(), any())).thenReturn(Optional.of(CURRENT_SECRET));

        ApplicationSecretDownloadResult result = service.downloadCurrentSecret("bad/app\r\nname");

        assertEquals("client-secret-bad_app__name.txt", result.getFileName());
    }

    // ---------- 内置客户端硬保护：master 的密钥由部署配置管理，不随库轮换 ----------

    @Test
    void generateRejectsTheBuiltInManagementClientWithoutWritingAnything() {
        ArgumentException failure = assertThrows(ArgumentException.class,
                () -> service.generate(OauthConstant.APP_ID_MASTER, null));

        assertThat(failure.getMessage()).contains("内置客户端").contains("部署配置");
        // 拒绝先于应用与租户校验：不读取应用，更不触碰 master 的数据。
        verify(applicationRepository, never()).getByAppId(anyString());
        verifyNoSecretMutation();
    }

    @Test
    void rotateRejectsTheBuiltInManagementClientWithoutWritingAnything() {
        ArgumentException failure = assertThrows(ArgumentException.class,
                () -> service.rotate(OauthConstant.APP_ID_MASTER, null));

        assertThat(failure.getMessage()).contains("内置客户端").contains("部署配置");
        verify(applicationRepository, never()).getByAppId(anyString());
        verifyNoSecretMutation();
    }

    @Test
    void revokeRejectsTheBuiltInManagementClientWithoutWritingAnything() {
        // 吊销以密钥主键入参：读出行、确认归属 master 后必须拒绝，不得改状态、不得回滚、不得动镜像。
        ApplicationClientSecret builtIn = new ApplicationClientSecret().setId(90L)
                .setAppId(OauthConstant.APP_ID_MASTER).setStatus("ACTIVE");
        when(applicationClientSecretRepository.getById(90L)).thenReturn(builtIn);

        ArgumentException failure = assertThrows(ArgumentException.class, () -> service.revoke(90L));

        assertThat(failure.getMessage()).contains("内置客户端").contains("部署配置");
        verify(applicationClientSecretRepository, never()).updateById(any(ApplicationClientSecret.class));
        verify(applicationClientSecretRepository, never()).findLatestRetiringByAppId(anyString());
        verify(applicationClientSecretRepository, never()).restoreRetiring(anyLong());
        verify(applicationRepository, never()).getByAppId(anyString());
        verifyNoSecretMutation();
    }

    @Test
    void downloadRejectsTheBuiltInManagementClientWithoutReadingTheMirror() {
        // 明文出口同样 fail-closed：能导出 master 的密钥，等于给 BFF 登录凭证另开一条外泄通道。
        when(applicationRepository.getByAppId(OauthConstant.APP_ID_MASTER)).thenReturn(new Application()
                .setId(1L).setAppId(OauthConstant.APP_ID_MASTER).setTenantId(OauthConstant.APP_ID_MASTER)
                .setAppType(AppTypeEnum.SERVER.getCode()));

        ArgumentException failure = assertThrows(ArgumentException.class,
                () -> service.downloadCurrentSecret(OauthConstant.APP_ID_MASTER));

        assertThat(failure.getMessage()).contains("内置客户端").contains("部署配置");
        // 拒绝先于任何镜像读取与整理写语句。
        verify(secretMirrorService, never()).resolveDisplaySecret(anyString(), any());
        verify(applicationClientSecretRepository, never()).revokeExpiredRetiring(anyString());
        verifyNoSecretMutation();
    }

    @Test
    void issuingIsRejectedAgainWhenTheDatabaseResolvesAnAliasToTheBuiltInClient() {
        // MySQL 列排序规则大小写不敏感：入参 «Master» 照样按应用标识查到 master。
        // 入参比对放行后，必须按库中规范标识再判一次，且先于「应用是否已有密钥」的读取与任何写入。
        when(applicationRepository.getByAppId("Master")).thenReturn(new Application().setId(1L)
                .setAppId(OauthConstant.APP_ID_MASTER).setTenantId("tenant-a")
                .setAppType(AppTypeEnum.SERVER.getCode()));

        ArgumentException generate = assertThrows(ArgumentException.class,
                () -> service.generate("Master", null));
        ArgumentException rotate = assertThrows(ArgumentException.class, () -> service.rotate("Master", null));

        assertThat(generate.getMessage()).contains("内置客户端");
        assertThat(rotate.getMessage()).contains("内置客户端");
        verify(applicationClientSecretRepository, never()).listByAppId(anyString());
        verifyNoSecretMutation();
    }

    // ---------- 过渡密钥到期整理：状态机闭合 ----------

    @Test
    void listingSecretsTidiesExpiredRetiringRowsBeforeReading() {
        when(applicationClientSecretRepository.listByAppId("server-app")).thenReturn(Collections.emptyList());

        service.listByApplication("server-app");

        InOrder order = inOrder(applicationClientSecretRepository);
        order.verify(applicationClientSecretRepository).revokeExpiredRetiring("server-app");
        order.verify(applicationClientSecretRepository).listByAppId("server-app");
    }

    @Test
    void downloadTidiesExpiredRetiringRowsBeforeTheDisplayGate() {
        when(secretMirrorService.resolveDisplaySecret("server-app", OLD_SECRET)).thenReturn(Optional.of(CURRENT_SECRET));

        service.downloadCurrentSecret("server-app");

        InOrder order = inOrder(applicationClientSecretRepository, secretMirrorService);
        order.verify(applicationClientSecretRepository).revokeExpiredRetiring("server-app");
        order.verify(secretMirrorService).resolveDisplaySecret("server-app", OLD_SECRET);
    }

    @Test
    void issuingAndRevokingNeverTidyExpiredRetiringRows() {
        // 整理只挂在读路径：签发、轮换、吊销不夹带额外的写语句。
        when(applicationClientSecretRepository.listByAppId("server-app")).thenReturn(Collections.emptyList());
        service.generate("server-app", LocalDateTime.now().plusDays(1));
        service.rotate("server-app", LocalDateTime.now().plusDays(1));
        when(applicationClientSecretRepository.getById(82L))
                .thenReturn(secretRow(82L, "ACTIVE", CURRENT_SECRET, null));
        when(applicationClientSecretRepository.updateById(any(ApplicationClientSecret.class))).thenReturn(true);
        service.revoke(82L);

        verify(applicationClientSecretRepository, never()).revokeExpiredRetiring(anyString());
    }

    private void verifyNoSecretMutation() {
        verify(applicationClientSecretRepository, never()).save(any(ApplicationClientSecret.class));
        verify(applicationClientSecretRepository, never()).retireActiveByAppId(anyString(), any(LocalDateTime.class));
        verify(secretMirrorService, never()).mirrorIssued(anyLong(), anyString(), anyString());
        verify(secretMirrorService, never()).mirrorRevoked(anyLong(), anyString(), anyString(), anyString(),
                org.mockito.ArgumentMatchers.anyBoolean());
        verify(applicationRepository, never()).updateSecretMirror(anyLong(), anyString(), any());
    }

    @Test
    void getStatusStatsClassifiesActiveSecretsByEffectiveExpiry() {
        lifetimeProperties.setMaxLifetime(Duration.ofDays(180));
        LocalDateTime now = LocalDateTime.now();
        // 无到期时间：有效；20 天后到期：临近；已过期 3 天：过期；
        // 到期时间填得很远但签发已超出最长寿命：按最长寿命判定为过期；缺签发时间：无法判定，只计入生效中
        when(applicationClientSecretRepository.list(any(Wrapper.class))).thenReturn(Arrays.asList(
                new ApplicationClientSecret().setId(1L).setStatus("ACTIVE").setIssuedAt(now.minusDays(10)),
                new ApplicationClientSecret().setId(2L).setStatus("ACTIVE").setIssuedAt(now.minusDays(1)).setExpiresAt(now.plusDays(20)),
                new ApplicationClientSecret().setId(3L).setStatus("ACTIVE").setIssuedAt(now.minusDays(40)).setExpiresAt(now.minusDays(3)),
                new ApplicationClientSecret().setId(4L).setStatus("ACTIVE").setIssuedAt(now.minusDays(200)).setExpiresAt(now.plusDays(200)),
                new ApplicationClientSecret().setId(5L).setStatus("ACTIVE")));

        ApplicationClientSecretStatusStatsVO result = service.getStatusStats(Duration.ofDays(30));

        assertEquals(5L, result.getActiveCount());
        assertEquals(1L, result.getExpiringCount());
        assertEquals(2L, result.getExpiredCount());
    }

    @Test
    void getStatusStatsRejectsNegativeWindow() {
        assertThrows(ArgumentException.class, () -> service.getStatusStats(Duration.ofDays(-1)));

        verifyNoInteractions(applicationClientSecretRepository);
    }

    private ApplicationClientSecret secretRow(Long id, String status, String rawSecret, LocalDateTime expiresAt) {
        return new ApplicationClientSecret().setId(id).setAppId("server-app").setStatus(status)
                .setSecretHash(ClientSecretHashes.sha256(rawSecret)).setSecretHint("....")
                .setIssuedAt(LocalDateTime.now().minusHours(1)).setExpiresAt(expiresAt);
    }

    private Application serverApplication() {
        return new Application().setId(1L).setAppId("server-app").setTenantId("tenant-a")
                .setAppType(AppTypeEnum.SERVER.getCode()).setAppSecret(OLD_SECRET);
    }
}
