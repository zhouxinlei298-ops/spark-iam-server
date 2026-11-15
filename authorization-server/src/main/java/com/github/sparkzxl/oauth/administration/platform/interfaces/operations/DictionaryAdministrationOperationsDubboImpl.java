package com.github.sparkzxl.oauth.administration.platform.interfaces.operations;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import com.github.sparkzxl.integration.admin.api.platform.dictionary.result.DictionaryEntryResult;
import com.github.sparkzxl.integration.admin.api.platform.dictionary.query.DictionaryQuery;
import com.github.sparkzxl.integration.admin.api.platform.dictionary.DictionaryAdministrationOperations;
import com.github.sparkzxl.oauth.administration.platform.application.model.DictVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.DictService;
import org.springframework.stereotype.Service;

/**
 * 字典管理操作 Dubbo 实现。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Service
@DubboService
@RequiredArgsConstructor
public class DictionaryAdministrationOperationsDubboImpl implements DictionaryAdministrationOperations {

    private final DictService dictService;
    private final com.github.sparkzxl.oauth.administration.platform.application.port.AdministrationDubboConsumerGuardPort consumerGuard;

    /**
     * {@inheritDoc}
     */
    @Override
    public List<DictionaryEntryResult> listDictionaries(DictionaryQuery query) {
        consumerGuard.assertAllowed();
        if (query == null || query.getDataType() == null) {
            return Collections.emptyList();
        }
        List<DictVO> dictVos = dictService.listByDataType(query.getDataType());
        return dictVos.stream()
                .map(DictionaryAdministrationOperationsDubboImpl::toDictionaryEntry)
                .collect(Collectors.toList());
    }

    private static DictionaryEntryResult toDictionaryEntry(DictVO vo) {
        return DictionaryEntryResult.builder()
                .id(vo.getId())
                .dataType(vo.getDataType())
                .dataTypeName(vo.getDataTypeName())
                .dataCode(vo.getDataCode())
                .dataName(vo.getDataName())
                .dataValue(vo.getDataValue())
                .remark(vo.getRemark())
                .sort(vo.getSort())
                .state(vo.getStatus() != null && vo.getStatus() ? 1 : 0)
                .build();
    }
}
