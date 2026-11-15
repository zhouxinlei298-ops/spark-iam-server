package com.github.sparkzxl.oauth.iam.telemetry.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.iam.server.grant.ExtensionAuthorizationGrantHandler;
import java.util.Collections;
import java.util.stream.Stream;
import com.github.sparkzxl.oauth.iam.telemetry.application.model.IamObservabilityEventDTO;
import com.github.sparkzxl.oauth.iam.telemetry.application.model.IamObservabilityEventVO;
import com.github.sparkzxl.oauth.iam.telemetry.domain.repository.IamObservabilityEventRepository;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.entity.IamObservabilityEvent;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * IamObservability事件服务实现测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class IamObservabilityEventServiceImplTest {

    @Test
    @SuppressWarnings("unchecked")
    void pageAddsDisplayNamesWithoutChangingStoredCodes() {
        IamObservabilityEventRepository repository = mock(IamObservabilityEventRepository.class);
        ObjectProvider<ExtensionAuthorizationGrantHandler> extensionGrantFlows = mock(ObjectProvider.class);
        when(extensionGrantFlows.orderedStream()).thenReturn(Stream.empty());

        IamObservabilityEvent entity = new IamObservabilityEvent()
                .setId(1L)
                .setDimension("AUTHORIZATION_SERVER")
                .setEventType("TOKEN_ISSUED")
                .setResult("SUCCESS")
                .setGrantType("authorization_code");
        Page<IamObservabilityEvent> records = new Page<>(1, 15);
        records.setRecords(Collections.singletonList(entity));
        when(repository.page(any(Page.class), any())).thenReturn(records);

        IamObservabilityEventServiceImpl service = new IamObservabilityEventServiceImpl(repository, extensionGrantFlows);

        IamObservabilityEventVO result = service.page(new Page<>(1, 15), new IamObservabilityEventDTO()).getRecords().get(0);

        assertEquals("AUTHORIZATION_SERVER", result.getDimension());
        assertEquals("TOKEN_ISSUED", result.getEventType());
        assertEquals("SUCCESS", result.getResult());
        assertEquals("authorization_code", result.getGrantType());
        assertEquals("授权服务器", result.getDimensionName());
        assertEquals("令牌签发", result.getEventTypeName());
        assertEquals("成功", result.getResultName());
        assertEquals("授权码", result.getGrantTypeName());
    }
}
