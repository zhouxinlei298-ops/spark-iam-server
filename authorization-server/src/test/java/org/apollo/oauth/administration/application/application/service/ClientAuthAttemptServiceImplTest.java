package org.apollo.oauth.administration.application.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import com.github.sparkzxl.core.support.ArgumentException;
import java.time.LocalDateTime;
import java.util.Collections;
import org.apollo.oauth.administration.application.application.model.ClientAuthAttemptDTO;
import org.apollo.oauth.administration.application.application.model.ClientAuthAttemptVO;
import org.apollo.oauth.administration.application.domain.repository.ApplicationRepository;
import org.apollo.oauth.administration.application.domain.repository.ClientAuthAttemptRepository;
import org.apollo.oauth.administration.application.infrastructure.entity.Application;
import org.apollo.oauth.administration.application.infrastructure.entity.ClientAuthAttempt;
import org.apollo.oauth.administration.shared.domain.constant.enums.ClientAuthAttemptIdentifierTypeEnum;
import org.apollo.oauth.administration.shared.domain.constant.enums.ClientAuthAttemptTypeEnum;
import org.apollo.oauth.administration.shared.infrastructure.security.RequestContextCurrentTenantProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 应用认证尝试审计查询的租户边界与脱敏输出测试。
 *
 * @author zhouxinlei
 * @since 2026-08-24
 */
@ExtendWith(MockitoExtension.class)
class ClientAuthAttemptServiceImplTest {

    @Mock
    private ClientAuthAttemptRepository attemptRepository;
    @Mock
    private ApplicationRepository applicationRepository;

    private ClientAuthAttemptServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ClientAuthAttemptServiceImpl(attemptRepository, applicationRepository,
                new RequestContextCurrentTenantProvider());
        RequestLocalContextHolder.setTenantId("tenant-a");
    }

    @AfterEach
    void tearDown() {
        RequestLocalContextHolder.remove();
    }

    @Test
    void queriesOnlyTheCurrentTenantApplicationAndReturnsSafeCredentialIdentifier() {
        when(applicationRepository.getByAppId("app-a"))
                .thenReturn(new Application().setAppId("app-a").setTenantId("tenant-a"));
        Page<ClientAuthAttempt> attempts = new Page<ClientAuthAttempt>(1, 10, 1);
        attempts.setRecords(Collections.singletonList(new ClientAuthAttempt().setId(1L).setTenantId("tenant-a")
                .setAppId("app-a").setIdentifier("non-reversible-username-hash")
                .setIdentifierType(ClientAuthAttemptIdentifierTypeEnum.USERNAME_HASH.getCode())
                .setAttemptType(ClientAuthAttemptTypeEnum.RESOURCE_OWNER_CREDENTIAL.getCode())
                .setSuccess(Boolean.FALSE).setOccurredAt(LocalDateTime.of(2026, 8, 24, 12, 0))));
        when(attemptRepository.page(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(attempts);

        Page<ClientAuthAttemptVO> result = service.page(new Page<ClientAuthAttempt>(1, 10),
                new ClientAuthAttemptDTO().setAppId("app-a")
                        .setAttemptType(ClientAuthAttemptTypeEnum.RESOURCE_OWNER_CREDENTIAL.getCode()));

        assertEquals(1, result.getRecords().size());
        assertEquals(ClientAuthAttemptTypeEnum.RESOURCE_OWNER_CREDENTIAL.getCode(),
                result.getRecords().get(0).getAttemptType());
        assertEquals("non-reversible-username-hash", result.getRecords().get(0).getIdentifier());
        verify(attemptRepository).page(any(Page.class), any(LambdaQueryWrapper.class));
    }

    @Test
    void rejectsAnApplicationOutsideTheCurrentTenantBeforeQueryingAuditHistory() {
        when(applicationRepository.getByAppId("app-b"))
                .thenReturn(new Application().setAppId("app-b").setTenantId("tenant-b"));

        assertThrows(ArgumentException.class, () -> service.page(new Page<ClientAuthAttempt>(1, 10),
                new ClientAuthAttemptDTO().setAppId("app-b")));

        verify(attemptRepository, never()).page(any(Page.class), any(LambdaQueryWrapper.class));
    }
}
