package com.github.sparkzxl.oauth.administration.oauth.infrastructure.adapter;

import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.administration.shared.contract.application.OAuthClientContextNotFoundException;
import com.github.sparkzxl.oauth.administration.shared.contract.application.OAuthClientContextSnapshot;
import com.github.sparkzxl.oauth.sharedkernel.application.ApplicationId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

/**
 * O认证客户端上下文快照查询适配器测试。
 *
 * @author zhouxinlei
 * @since 2026-07-28
 */
@ExtendWith(MockitoExtension.class)
class OAuthClientContextSnapshotQueryAdapterTest {

    @Mock
    private ApplicationRepository applicationRepository;

    private OAuthClientContextSnapshotQueryAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new OAuthClientContextSnapshotQueryAdapter(applicationRepository);
    }

    @Test
    void returnsOnlyTheClientTenantContext() {
        when(applicationRepository.getByAppId("client-a"))
                .thenReturn(new Application().setAppId("client-a").setTenantId("tenant-a"));

        OAuthClientContextSnapshot result = adapter.findByClientId(ApplicationId.of("client-a"));

        assertEquals("client-a", result.getClientId().getValue());
        assertEquals("tenant-a", result.getTenantId().getValue());
    }

    @Test
    void failsExplicitlyWhenApplicationIsNotFound() {
        when(applicationRepository.getByAppId("client-a")).thenReturn(null);

        assertThrows(OAuthClientContextNotFoundException.class,
                () -> adapter.findByClientId(ApplicationId.of("client-a")));
    }
}
