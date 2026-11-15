package com.github.sparkzxl.oauth.administration.authentication.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import com.github.sparkzxl.core.support.ArgumentException;
import java.time.LocalDateTime;
import java.util.Collections;
import com.github.sparkzxl.oauth.administration.authentication.application.model.ClientAuthAttemptDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.ClientAuthAttemptVO;
import com.github.sparkzxl.oauth.administration.authentication.application.port.ApplicationTenantQueryPort;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.ClientAuthAttemptRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.ClientAuthAttempt;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.ClientAuthAttemptIdentifierTypeEnum;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.ClientAuthAttemptTypeEnum;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestContextCurrentTenantProvider;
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
    private ApplicationTenantQueryPort applicationRepository;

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
        when(applicationRepository.findTenantId("app-a"))
                .thenReturn("tenant-a");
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
        when(applicationRepository.findTenantId("app-b"))
                .thenReturn("tenant-b");

        assertThrows(ArgumentException.class, () -> service.page(new Page<ClientAuthAttempt>(1, 10),
                new ClientAuthAttemptDTO().setAppId("app-b")));

        verify(attemptRepository, never()).page(any(Page.class), any(LambdaQueryWrapper.class));
    }
}
