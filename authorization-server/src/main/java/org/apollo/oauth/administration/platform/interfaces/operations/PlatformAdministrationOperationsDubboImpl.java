package org.apollo.oauth.administration.platform.interfaces.operations;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import org.apollo.oauth.administration.api.platform.AreaQuery;
import org.apollo.oauth.administration.api.platform.AreaResult;
import org.apollo.oauth.administration.api.platform.AreaTreeResult;
import org.apollo.oauth.administration.api.platform.DictionaryEntryResult;
import org.apollo.oauth.administration.api.platform.DictionaryQuery;
import org.apollo.oauth.administration.api.platform.PlatformAdministrationOperations;
import org.apollo.oauth.administration.platform.application.model.AreaDTO;
import org.apollo.oauth.administration.platform.application.model.AreaTree;
import org.apollo.oauth.administration.platform.application.model.AreaVO;
import org.apollo.oauth.administration.platform.application.model.DictVO;
import org.apollo.oauth.administration.platform.application.service.AreaService;
import org.apollo.oauth.administration.platform.application.service.DictService;
import org.springframework.stereotype.Service;

/**
 * 平台管理操作 Dubbo 实现。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Service
@DubboService
@RequiredArgsConstructor
public class PlatformAdministrationOperationsDubboImpl implements PlatformAdministrationOperations {

    private final AreaService areaService;
    private final DictService dictService;

    /**
     * {@inheritDoc}
     */
    @Override
    public List<DictionaryEntryResult> listDictionaries(DictionaryQuery query) {
        if (query == null || query.getDataType() == null) {
            return Collections.emptyList();
        }
        List<DictVO> dictVos = dictService.listByDataType(query.getDataType());
        return dictVos.stream()
                .map(PlatformAdministrationOperationsDubboImpl::toDictionaryEntry)
                .collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<AreaResult> listAreas(AreaQuery query) {
        AreaDTO areaDto = toAreaDto(query);
        List<AreaVO> areaVos = areaService.list(areaDto);
        return areaVos.stream()
                .map(PlatformAdministrationOperationsDubboImpl::toAreaResult)
                .collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<AreaTreeResult> areaTree(AreaQuery query) {
        AreaDTO areaDto = toAreaDto(query);
        List<AreaTree> areaTrees = areaService.areaTreeList(areaDto);
        return areaTrees.stream()
                .map(PlatformAdministrationOperationsDubboImpl::toAreaTreeResult)
                .collect(Collectors.toList());
    }

    private static AreaDTO toAreaDto(AreaQuery query) {
        if (query == null) {
            return new AreaDTO();
        }
        AreaDTO dto = new AreaDTO();
        dto.setLevel(query.getLevel());
        dto.setStatus(query.getStatus());
        dto.setPid(query.getParentId());
        return dto;
    }

    private static AreaResult toAreaResult(AreaVO vo) {
        return AreaResult.builder()
                .id(vo.getId())
                .value(vo.getValue())
                .label(vo.getLabel())
                .pid(vo.getPid())
                .level(vo.getLevel())
                .universalStandardCode(vo.getUniversalStandardCode())
                .sort(vo.getSort())
                .status(vo.getStatus())
                .build();
    }

    private static AreaTreeResult toAreaTreeResult(AreaTree tree) {
        List<AreaTreeResult> children = tree.getChildren() == null
                ? Collections.emptyList()
                : tree.getChildren().stream()
                  .map(PlatformAdministrationOperationsDubboImpl::toAreaTreeResult)
                  .collect(Collectors.toList());
        return AreaTreeResult.builder()
                .id(tree.getId())
                .value(String.valueOf(tree.getId()))
                .label(tree.getLabel())
                .pid(String.valueOf(tree.getParentId()))
                .level(tree.getLevel())
                .status(null)
                .children(children)
                .build();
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
