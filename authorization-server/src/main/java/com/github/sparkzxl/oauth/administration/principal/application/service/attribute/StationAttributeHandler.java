package com.github.sparkzxl.oauth.administration.principal.application.service.attribute;

import com.baomidou.mybatisplus.extension.service.IService;
import java.util.List;
import java.util.function.Function;
import com.github.sparkzxl.oauth.administration.principal.application.service.attribute.AbstractExtendedAttributeHandler;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.StationAttributeRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.StationAttribute;
import com.github.sparkzxl.oauth.administration.shared.domain.model.attribute.ExtendedAttribute;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 岗位属性策略
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Component
public class StationAttributeHandler extends AbstractExtendedAttributeHandler<StationAttribute> {

    @Autowired
    private StationAttributeRepository stationAttributeRepository;

    /**
     * {@inheritDoc}
     */
    @Override
    public String templateCode() {
        return "station";
    }

    @Override
    protected IService<StationAttribute> getAttributeRepository() {
        return stationAttributeRepository;
    }

    @Override
    protected Function<StationAttribute, Long> ownerIdExtractor() {
        return StationAttribute::getStationId;
    }

    @Override
    protected String ownerIdColumn() {
        return "station_id";
    }

    @Override
    protected String fieldCodeOf(StationAttribute row) {
        return row.getFieldCode();
    }

    @Override
    protected String fieldValueOf(StationAttribute row) {
        return row.getFieldValue();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void saveAttribute(ExtendedAttribute extendedAttribute) {
        stationAttributeRepository.saveAttributeBatch(extendedAttribute);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void deleteByOwnerId(Long ownerId) {
        stationAttributeRepository.deleteAttributeByOwnerId(ownerId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void deletePhysicalByOwnerId(Long ownerId) {
        stationAttributeRepository.deletePhysicalAttributeByOwnerId(ownerId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void deleteByOwnerIds(List<Long> ownerIds) {
        stationAttributeRepository.deleteAttributeByOwnerIds(ownerIds);
    }
}
