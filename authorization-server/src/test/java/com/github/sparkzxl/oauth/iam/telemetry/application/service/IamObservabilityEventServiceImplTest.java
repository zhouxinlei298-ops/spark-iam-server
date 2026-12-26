package com.github.sparkzxl.oauth.iam.telemetry.application.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.github.sparkzxl.core.support.ArgumentException;
import com.github.sparkzxl.iam.server.event.AuthorizationServerEventType;
import com.github.sparkzxl.iam.server.grant.ExtensionAuthorizationGrantHandler;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import com.github.sparkzxl.oauth.iam.telemetry.application.model.IamObservabilityEventDTO;
import com.github.sparkzxl.oauth.iam.telemetry.application.model.IamObservabilityEventVO;
import com.github.sparkzxl.oauth.iam.telemetry.domain.repository.IamObservabilityEventRepository;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.entity.IamObservabilityEvent;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * IamObservability事件服务实现测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class IamObservabilityEventServiceImplTest {

    /** 只取指定列的查询在构造时就要解析实体的列映射，纯单元测试里需要先登记表信息。 */
    @BeforeAll
    static void initTableMetadata() {
        TableInfoHelper.initTableInfo(
                new org.apache.ibatis.builder.MapperBuilderAssistant(new MybatisConfiguration(), ""), IamObservabilityEvent.class);
    }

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

    @Test
    @SuppressWarnings("unchecked")
    void countSinceGroupsEventsByType() {
        IamObservabilityEventRepository repository = mock(IamObservabilityEventRepository.class);
        ObjectProvider<ExtensionAuthorizationGrantHandler> extensionGrantFlows = mock(ObjectProvider.class);
        when(repository.list(any(Wrapper.class))).thenReturn(Arrays.asList(
                event("AUTHORIZATION"), event("AUTHORIZATION"), event("TOKEN_ISSUED"),
                event("REFRESH_TOKEN_REPLAY"), event("FUTURE_UNKNOWN_TYPE"), event(" ")));
        IamObservabilityEventServiceImpl service = new IamObservabilityEventServiceImpl(repository, extensionGrantFlows);

        Map<AuthorizationServerEventType, Long> counts =
                service.countSince(LocalDateTime.of(2026, 12, 26, 0, 0));

        assertEquals(2L, counts.get(AuthorizationServerEventType.AUTHORIZATION));
        assertEquals(1L, counts.get(AuthorizationServerEventType.TOKEN_ISSUED));
        assertEquals(1L, counts.get(AuthorizationServerEventType.REFRESH_TOKEN_REPLAY));
        // 没出现的事件类型不占键；空值与未知类型（框架升级新增）不计数
        assertEquals(3, counts.size());
        verify(repository, times(1)).list(any(Wrapper.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void countSinceRejectsMissingStart() {
        IamObservabilityEventRepository repository = mock(IamObservabilityEventRepository.class);
        ObjectProvider<ExtensionAuthorizationGrantHandler> extensionGrantFlows = mock(ObjectProvider.class);
        IamObservabilityEventServiceImpl service = new IamObservabilityEventServiceImpl(repository, extensionGrantFlows);

        assertThrows(ArgumentException.class, () -> service.countSince(null));

        verifyNoInteractions(repository);
    }

    private IamObservabilityEvent event(String eventType) {
        return new IamObservabilityEvent().setDimension("AUTHORIZATION_SERVER").setEventType(eventType);
    }
}
