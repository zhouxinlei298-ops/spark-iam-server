package org.apollo.oauth.administration.organization.application.service.attribute;

import com.baomidou.mybatisplus.extension.service.IService;
import java.util.List;
import java.util.function.Function;
import org.apollo.oauth.administration.access.application.service.attribute.AbstractExtendedAttributeHandler;
import org.apollo.oauth.administration.organization.application.service.OrganizationProtectedAttributeCoordinator;
import org.apollo.oauth.administration.organization.application.service.OrganizationProtectedAttributeQueryService;
import org.apollo.oauth.administration.organization.domain.repository.OrganizationAttributeRepository;
import org.apollo.oauth.administration.organization.infrastructure.entity.OrganizationAttribute;
import org.apollo.oauth.administration.shared.domain.model.attribute.ExtendedAttribute;
import org.apollo.oauth.administration.shared.domain.model.common.AttributeCondition;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 组织属性策略
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Component
public class OrganizationAttributeHandler extends AbstractExtendedAttributeHandler<OrganizationAttribute> {

    @Autowired
    private OrganizationAttributeRepository organizationAttributeRepository;

    @Autowired
    private OrganizationProtectedAttributeCoordinator protectedAttributeCoordinator;

    @Autowired
    private OrganizationProtectedAttributeQueryService protectedAttributeQueryService;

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

    /**
     * {@inheritDoc}
     */
    @Override
    public void saveAttribute(ExtendedAttribute extendedAttribute) {
        protectedAttributeCoordinator.save(extendedAttribute);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void deleteByOwnerId(Long ownerId) {
        protectedAttributeCoordinator.deleteByOwnerId(ownerId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void deletePhysicalByOwnerId(Long ownerId) {
        protectedAttributeCoordinator.deletePhysicalByOwnerId(ownerId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void deleteByOwnerIds(List<Long> ownerIds) {
        protectedAttributeCoordinator.deleteByOwnerIds(ownerIds);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Long> findOwnerIds(List<AttributeCondition> conditionList) {
        return protectedAttributeQueryService.findOwnerIds(conditionList);
    }
}
