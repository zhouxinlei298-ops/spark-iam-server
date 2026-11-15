package com.github.sparkzxl.oauth.administration.platform.interfaces.operations;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import com.github.sparkzxl.integration.admin.api.platform.area.query.AreaQuery;
import com.github.sparkzxl.integration.admin.api.platform.area.result.AreaResult;
import com.github.sparkzxl.integration.admin.api.platform.area.result.AreaTreeResult;
import com.github.sparkzxl.integration.admin.api.platform.area.AreaAdministrationOperations;
import com.github.sparkzxl.oauth.administration.platform.application.model.AreaDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.AreaTree;
import com.github.sparkzxl.oauth.administration.platform.application.model.AreaVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.AreaService;
import org.springframework.stereotype.Service;

/**
 * 区域管理操作 Dubbo 实现。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Service
@DubboService
@RequiredArgsConstructor
public class AreaAdministrationOperationsDubboImpl implements AreaAdministrationOperations {

    private final AreaService areaService;
    private final com.github.sparkzxl.oauth.administration.platform.application.port.AdministrationDubboConsumerGuardPort consumerGuard;

    /**
     * {@inheritDoc}
     */
    @Override
    public List<AreaResult> listAreas(AreaQuery query) {
        consumerGuard.assertAllowed();
        AreaDTO areaDto = toAreaDto(query);
        List<AreaVO> areaVos = areaService.list(areaDto);
        return areaVos.stream()
                .map(AreaAdministrationOperationsDubboImpl::toAreaResult)
                .collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<AreaTreeResult> areaTree(AreaQuery query) {
        consumerGuard.assertAllowed();
        AreaDTO areaDto = toAreaDto(query);
        List<AreaTree> areaTrees = areaService.areaTreeList(areaDto);
        return areaTrees.stream()
                .map(AreaAdministrationOperationsDubboImpl::toAreaTreeResult)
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
                  .map(AreaAdministrationOperationsDubboImpl::toAreaTreeResult)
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

}
