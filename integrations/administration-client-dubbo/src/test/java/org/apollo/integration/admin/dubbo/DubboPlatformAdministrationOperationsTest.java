package org.apollo.integration.admin.dubbo;

import java.util.Collections;
import java.util.List;
import org.apollo.oauth.administration.api.platform.AreaQuery;
import org.apollo.oauth.administration.api.platform.AreaResult;
import org.apollo.oauth.administration.api.platform.AreaTreeResult;
import org.apollo.oauth.administration.api.platform.DictionaryEntryResult;
import org.apollo.oauth.administration.api.platform.DictionaryQuery;
import org.apollo.oauth.administration.api.platform.PlatformAdministrationOperations;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Dubbo平台管理Operations测试。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@ExtendWith(MockitoExtension.class)
class DubboPlatformAdministrationOperationsTest {

    @Mock
    private PlatformAdministrationOperations delegate;

    private DubboPlatformAdministrationOperations operations;

    @BeforeEach
    void setUp() {
        operations = new DubboPlatformAdministrationOperations();
        // 通过反射注入 mock 委托（该字段由 Dubbo 在运行时设置）
        org.springframework.test.util.ReflectionTestUtils.setField(operations, "delegate", delegate);
    }

    @Test
    void listDictionariesDelegatesToServer() {
        DictionaryQuery query = DictionaryQuery.builder().dataType("user_status").build();
        List<DictionaryEntryResult> expected = Collections.singletonList(
                DictionaryEntryResult.builder().dataType("user_status").dataCode("1").build());
        when(delegate.listDictionaries(query)).thenReturn(expected);

        List<DictionaryEntryResult> result = operations.listDictionaries(query);

        assertThat(result).isSameAs(expected);
        verify(delegate).listDictionaries(query);
    }

    @Test
    void listAreasDelegatesToServer() {
        AreaQuery query = AreaQuery.builder().level(2).build();
        List<AreaResult> expected = Collections.singletonList(
                AreaResult.builder().id(1L).label("北京市").build());
        when(delegate.listAreas(query)).thenReturn(expected);

        List<AreaResult> result = operations.listAreas(query);

        assertThat(result).isSameAs(expected);
        verify(delegate).listAreas(query);
    }

    @Test
    void areaTreeDelegatesToServer() {
        AreaQuery query = AreaQuery.builder().level(1).build();
        List<AreaTreeResult> expected = Collections.singletonList(
                AreaTreeResult.builder().id(1L).label("中国").build());
        when(delegate.areaTree(query)).thenReturn(expected);

        List<AreaTreeResult> result = operations.areaTree(query);

        assertThat(result).isSameAs(expected);
        verify(delegate).areaTree(query);
    }
}
