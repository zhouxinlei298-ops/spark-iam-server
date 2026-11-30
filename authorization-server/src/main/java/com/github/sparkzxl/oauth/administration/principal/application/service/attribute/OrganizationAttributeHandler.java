package com.github.sparkzxl.oauth.administration.principal.application.service.attribute;

import com.baomidou.mybatisplus.extension.service.IService;
import java.util.List;
import java.util.function.Function;
import com.github.sparkzxl.oauth.administration.principal.application.service.attribute.AbstractExtendedAttributeHandler;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.OrganizationAttributeRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.OrganizationAttribute;
import com.github.sparkzxl.oauth.administration.shared.domain.model.attribute.ExtendedAttribute;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 组织属性策略
 *
 * <p>组织动态属性的受保护读写能力已整体移除，本策略按普通 EAV 属性直接读写组织属性表；
 * 扩展属性条件查询使用基类的通用实现。</p>
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Component
public class OrganizationAttributeHandler extends AbstractExtendedAttributeHandler<OrganizationAttribute> {

    @Autowired
    private OrganizationAttributeRepository organizationAttributeRepository;

    /**
     * {@inheritDoc}
     */
    @Override
    public String templateCode() {
        return "organization";
    }

    @Override
    protected IService<OrganizationAttribute> getAttributeRepository() {
        return organizationAttributeRepository;
    }

    @Override
    protected Function<OrganizationAttribute, Long> ownerIdExtractor() {
        return OrganizationAttribute::getOrganizationId;
    }

    @Override
    protected String ownerIdColumn() {
        return "organization_id";
    }

    @Override
    protected String fieldCodeOf(OrganizationAttribute row) {
        return row.getFieldCode();
    }

    @Override
    protected String fieldValueOf(OrganizationAttribute row) {
        return row.getFieldValue();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void saveAttribute(ExtendedAttribute extendedAttribute) {
        organizationAttributeRepository.saveAttributeBatch(extendedAttribute);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void deleteByOwnerId(Long ownerId) {
        organizationAttributeRepository.deleteAttributeByOwnerId(ownerId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void deletePhysicalByOwnerId(Long ownerId) {
        organizationAttributeRepository.deletePhysicalAttributeByOwnerId(ownerId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void deleteByOwnerIds(List<Long> ownerIds) {
        organizationAttributeRepository.deleteAttributeByOwnerIds(ownerIds);
    }
}
