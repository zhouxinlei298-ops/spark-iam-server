package com.github.sparkzxl.integration.admin.dubbo;

import java.util.Collections;
import java.util.List;
import com.github.sparkzxl.integration.admin.api.platform.dictionary.result.DictionaryEntryResult;
import com.github.sparkzxl.integration.admin.api.platform.dictionary.query.DictionaryQuery;
import com.github.sparkzxl.integration.admin.api.platform.dictionary.DictionaryAdministrationOperations;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Dubbo字典管理操作测试。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@ExtendWith(MockitoExtension.class)
class DubboDictionaryAdministrationOperationsTest {

    @Mock
    private DictionaryAdministrationOperations delegate;

    private DubboDictionaryAdministrationOperations operations;

    @BeforeEach
    void setUp() {
        operations = new DubboDictionaryAdministrationOperations();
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

}
