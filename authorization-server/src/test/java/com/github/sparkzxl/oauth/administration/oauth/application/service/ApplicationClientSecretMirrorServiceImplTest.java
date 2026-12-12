package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.github.sparkzxl.core.support.ArgumentException;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationVO;
import com.github.sparkzxl.oauth.administration.oauth.domain.model.ClientSecretHashes;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientSecretRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationRepository;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 客户端密钥明文镜像服务测试：写时同步与读时门控（ADR-0018）。
 *
 * @author zhouxinlei
 * @since 2026-12-09
 */
@ExtendWith(MockitoExtension.class)
class ApplicationClientSecretMirrorServiceImplTest {

    private static final String OLD_SECRET = "old-secret-plaintext";
    private static final String CURRENT_SECRET = "current-secret-plaintext";

    @Mock
    private ApplicationRepository applicationRepository;
    @Mock
    private ApplicationClientSecretRepository applicationClientSecretRepository;

    private ApplicationClientSecretMirrorServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ApplicationClientSecretMirrorServiceImpl(applicationRepository, applicationClientSecretRepository);
    }

    // ---------- 读时门控（单应用） ----------

    @Test
    void returnsTheMirrorWhenItsHashIsAmongTheActiveHashes() {
        when(applicationClientSecretRepository.listActiveHashesByAppId("server-app"))
                .thenReturn(hashes(ClientSecretHashes.sha256(CURRENT_SECRET)));

        Optional<String> secret = service.resolveDisplaySecret("server-app", CURRENT_SECRET);

        assertThat(secret).contains(CURRENT_SECRET);
        verify(applicationClientSecretRepository, times(1)).listActiveHashesByAppId("server-app");
    }

    @Test
    void hidesTheMirrorWhenNoActiveHashMatchesIt() {
        // 轮换后脱节：镜像仍是旧明文，而当前有效哈希已是另一把密钥（旧明文只剩过渡/已吊销行，不在集合内）。
        when(applicationClientSecretRepository.listActiveHashesByAppId("server-app"))
                .thenReturn(hashes(ClientSecretHashes.sha256("rotated-secret")));

        Optional<String> secret = service.resolveDisplaySecret("server-app", OLD_SECRET);

        assertThat(secret).isEmpty();
    }

    @Test
    void hidesTheMirrorWhenTheApplicationHasNoActiveHash() {
        when(applicationClientSecretRepository.listActiveHashesByAppId("server-app"))
                .thenReturn(Collections.<String>emptySet());

        assertThat(service.resolveDisplaySecret("server-app", CURRENT_SECRET)).isEmpty();
    }

    @Test
    void doesNotQueryWhenTheMirrorIsBlank() {
        assertThat(service.resolveDisplaySecret("server-app", " ")).isEmpty();
        assertThat(service.resolveDisplaySecret("server-app", null)).isEmpty();
        assertThat(service.resolveDisplaySecret(null, CURRENT_SECRET)).isEmpty();

        verify(applicationClientSecretRepository, never()).listActiveHashesByAppId(anyString());
    }

    // ---------- 读时门控（批量） ----------

    @Test
    void gatesEveryViewWithASingleQueryAndBlanksOnlyTheStaleMirrors() {
        ApplicationVO consistent = view("app-a", CURRENT_SECRET);
        ApplicationVO stale = view("app-b", OLD_SECRET);
        ApplicationVO publicClient = view("app-c", null);
        Map<String, Set<String>> active = new HashMap<>();
        active.put("app-a", hashes(ClientSecretHashes.sha256(CURRENT_SECRET)));
        active.put("app-b", hashes(ClientSecretHashes.sha256("rotated-secret")));
        when(applicationClientSecretRepository.mapActiveHashesByAppIds(any())).thenReturn(active);

        service.applyDisplayGate(Arrays.asList(consistent, stale, publicClient));

        assertThat(consistent.getAppSecret()).isEqualTo(CURRENT_SECRET);
        assertThat(stale.getAppSecret()).isNull();
        assertThat(publicClient.getAppSecret()).isNull();
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Collection<String>> appIds = ArgumentCaptor.forClass(Collection.class);
        verify(applicationClientSecretRepository, times(1)).mapActiveHashesByAppIds(appIds.capture());
        assertThat(appIds.getValue()).containsOnly("app-a", "app-b");
    }

    @Test
    void skipsTheQueryWhenNoViewCarriesASecret() {
        service.applyDisplayGate(Arrays.asList(view("app-a", null), null, view("app-b", "")));
        service.applyDisplayGate(Collections.<ApplicationVO>emptyList());
        service.applyDisplayGate(null);

        verify(applicationClientSecretRepository, never()).mapActiveHashesByAppIds(any());
    }

    @Test
    void blanksMirrorsWhoseActiveRowsAreExpiredOrMissing() {
        // 过期或查不到有效行的应用不在映射里：镜像一律置空（fail-closed）。
        ApplicationVO expired = view("app-a", CURRENT_SECRET);
        ApplicationVO missing = view("app-b", CURRENT_SECRET);
        when(applicationClientSecretRepository.mapActiveHashesByAppIds(any()))
                .thenReturn(Collections.<String, Set<String>>emptyMap());

        service.applyDisplayGate(Arrays.asList(expired, missing));

        assertThat(expired.getAppSecret()).isNull();
        assertThat(missing.getAppSecret()).isNull();
    }

    // ---------- 写时同步：签发 ----------

    @Test
    void mirrorsTheIssuedSecret() {
        service.mirrorIssued(1L, "server-app", "issued-secret");

        verify(applicationRepository, times(1)).updateSecretMirror(1L, "server-app", "issued-secret");
    }

    @Test
    void rejectsIssuingWithoutTheIdentifiersOrTheNewSecret() {
        assertThrows(ArgumentException.class, () -> service.mirrorIssued(null, "server-app", "issued-secret"));
        assertThrows(ArgumentException.class, () -> service.mirrorIssued(1L, " ", "issued-secret"));
        assertThrows(ArgumentException.class, () -> service.mirrorIssued(1L, "server-app", " "));

        verify(applicationRepository, never()).updateSecretMirror(anyLong(), anyString(), any());
    }

    // ---------- 写时同步：吊销与回滚 ----------

    @Test
    void clearsTheMirrorWhenTheMirroredSecretIsRevokedWithoutRollback() {
        service.mirrorRevoked(1L, "server-app", CURRENT_SECRET, ClientSecretHashes.sha256(CURRENT_SECRET), false);

        verify(applicationRepository, times(1)).updateSecretMirror(1L, "server-app", null);
    }

    @Test
    void clearsTheMirrorWhenARollbackRestoredThePreviousSecret() {
        // 回滚恢复的上一把密钥明文在轮换时已被替换、不可再得：镜像只能清空，绝不保留已吊销的新密钥。
        service.mirrorRevoked(1L, "server-app", CURRENT_SECRET, ClientSecretHashes.sha256(CURRENT_SECRET), true);

        verify(applicationRepository, times(1)).updateSecretMirror(1L, "server-app", null);
    }

    @Test
    void writesNothingWhenAnUnrelatedRetiringSecretIsRevoked() {
        // 吊销的是更早的过渡密钥：当前密钥不受影响，镜像与暂存都无需变更。
        service.mirrorRevoked(1L, "server-app", CURRENT_SECRET, ClientSecretHashes.sha256(OLD_SECRET), false);

        verify(applicationRepository, never()).updateSecretMirror(anyLong(), anyString(), any());
    }

    @Test
    void rejectsRevokingWithoutTheApplicationIdentifiers() {
        assertThrows(ArgumentException.class,
                () -> service.mirrorRevoked(null, "server-app", CURRENT_SECRET, "revoked-hash", false));
        assertThrows(ArgumentException.class,
                () -> service.mirrorRevoked(1L, " ", CURRENT_SECRET, "revoked-hash", false));

        verify(applicationRepository, never()).updateSecretMirror(anyLong(), anyString(), any());
    }

    private Set<String> hashes(String... values) {
        return new HashSet<>(Arrays.asList(values));
    }

    private ApplicationVO view(String appId, String appSecret) {
        return new ApplicationVO().setAppId(appId).setAppSecret(appSecret);
    }
}
