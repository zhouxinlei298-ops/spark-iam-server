package com.github.sparkzxl.oauth.administration.principal.application.service.attribute;

import com.baomidou.mybatisplus.extension.service.IService;
import java.util.List;
import java.util.function.Function;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.RoleAttributeRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RoleAttribute;
import com.github.sparkzxl.oauth.administration.shared.domain.model.attribute.ExtendedAttribute;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 角色属性策略
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Component
public class RoleAttributeHandler extends AbstractExtendedAttributeHandler<RoleAttribute> {

    @Autowired
    private RoleAttributeRepository roleAttributeRepository;

    /**
     * {@inheritDoc}
     */
    @Override
    public String templateCode() {
        return "role";
    }

    @Override
    protected IService<RoleAttribute> getAttributeRepository() {
        return roleAttributeRepository;
    }

    @Override
    protected Function<RoleAttribute, Long> ownerIdExtractor() {
        return RoleAttribute::getRoleId;
    }

    @Override
    protected String ownerIdColumn() {
        return "role_id";
    }

    @Override
    protected String fieldCodeOf(RoleAttribute row) {
        return row.getFieldCode();
    }

    @Override
    protected String fieldValueOf(RoleAttribute row) {
        return row.getFieldValue();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void saveAttribute(ExtendedAttribute extendedAttribute) {
        roleAttributeRepository.saveAttributeBatch(extendedAttribute);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void deleteByOwnerId(Long ownerId) {
        roleAttributeRepository.deleteAttributeByOwnerId(ownerId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void deletePhysicalByOwnerId(Long ownerId) {
        roleAttributeRepository.deletePhysicalAttributeByOwnerId(ownerId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void deleteByOwnerIds(List<Long> ownerIds) {
        roleAttributeRepository.deleteAttributeByOwnerIds(ownerIds);
    }
}
