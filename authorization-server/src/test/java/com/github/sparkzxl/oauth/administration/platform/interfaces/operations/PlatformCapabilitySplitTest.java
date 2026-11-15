package com.github.sparkzxl.oauth.administration.platform.interfaces.operations;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collections;
import java.util.stream.Collectors;
import com.github.sparkzxl.integration.admin.api.platform.area.AreaAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.platform.dictionary.DictionaryAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.platform.dictionary.query.DictionaryQuery;
import com.github.sparkzxl.oauth.administration.platform.application.service.DictService;
import org.apache.dubbo.config.annotation.DubboService;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 保证两个能力分别导出，禁止恢复混合 SDK 或依赖 Dubbo 的首接口选择行为。 */
class PlatformCapabilitySplitTest {
    @Test
    void eachDubboProviderExportsExactlyOneResourceContract() {
        assertArrayEquals(new Class<?>[]{AreaAdministrationOperations.class},
                AreaAdministrationOperationsDubboImpl.class.getInterfaces());
        assertArrayEquals(new Class<?>[]{DictionaryAdministrationOperations.class},
                DictionaryAdministrationOperationsDubboImpl.class.getInterfaces());
        assertNotNull(AreaAdministrationOperationsDubboImpl.class.getAnnotation(DubboService.class));
        assertNotNull(DictionaryAdministrationOperationsDubboImpl.class.getAnnotation(DubboService.class));
        assertEquals(Collections.singleton("listDictionaries"), Arrays.stream(
                DictionaryAdministrationOperations.class.getDeclaredMethods()).map(Method::getName).collect(Collectors.toSet()));
        assertEquals(2, AreaAdministrationOperations.class.getDeclaredMethods().length);
        assertThrows(ClassNotFoundException.class, () -> Class.forName(
                "com.github.sparkzxl.integration.admin.api.platform.PlatformAdministrationOperations"));
    }

    @Test
    void dictionaryMissingQueryRemainsEmptyWithoutAccessingService() {
        DictService service = mock(DictService.class);
        DictionaryAdministrationOperationsDubboImpl provider = new DictionaryAdministrationOperationsDubboImpl(service, org.mockito.Mockito.mock(com.github.sparkzxl.oauth.administration.platform.infrastructure.security.AdministrationDubboConsumerGuard.class));
        assertTrue(provider.listDictionaries(null).isEmpty());
        assertTrue(provider.listDictionaries(DictionaryQuery.builder().build()).isEmpty());
        verifyNoInteractions(service);
    }

    @Test
    void dictionaryFailureIsNotTurnedIntoAnEmptySuccess() {
        DictService service = mock(DictService.class);
        RuntimeException failure = new IllegalStateException("unavailable");
        when(service.listByDataType("status")).thenThrow(failure);
        DictionaryAdministrationOperationsDubboImpl provider = new DictionaryAdministrationOperationsDubboImpl(service, org.mockito.Mockito.mock(com.github.sparkzxl.oauth.administration.platform.infrastructure.security.AdministrationDubboConsumerGuard.class));
        assertSame(failure, assertThrows(IllegalStateException.class, () -> provider.listDictionaries(
                DictionaryQuery.builder().dataType("status").build())));
        verify(service).listByDataType("status");
    }
}
