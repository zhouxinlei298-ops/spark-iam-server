package com.github.sparkzxl.oauth.administration.principal.application.service.attribute;

import com.baomidou.mybatisplus.extension.service.IService;
import java.util.List;
import java.util.function.Function;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.MenuAttributeRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.MenuAttribute;
import com.github.sparkzxl.oauth.administration.shared.domain.model.attribute.ExtendedAttribute;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 菜单属性策略
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Component
public class MenuAttributeHandler extends AbstractExtendedAttributeHandler<MenuAttribute> {

    @Autowired
    private MenuAttributeRepository menuAttributeRepository;

    /**
     * {@inheritDoc}
     */
    @Override
    public String templateCode() {
        return "menu";
    }

    @Override
    protected IService<MenuAttribute> getAttributeRepository() {
        return menuAttributeRepository;
    }

    @Override
    protected Function<MenuAttribute, Long> ownerIdExtractor() {
        return MenuAttribute::getMenuId;
    }

    @Override
    protected String ownerIdColumn() {
        return "menu_id";
    }

    @Override
    protected String fieldCodeOf(MenuAttribute row) {
        return row.getFieldCode();
    }

    @Override
    protected String fieldValueOf(MenuAttribute row) {
        return row.getFieldValue();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void saveAttribute(ExtendedAttribute extendedAttribute) {
        menuAttributeRepository.saveAttributeBatch(extendedAttribute);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void deleteByOwnerId(Long ownerId) {
        menuAttributeRepository.deleteAttributeByOwnerId(ownerId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void deletePhysicalByOwnerId(Long ownerId) {
        menuAttributeRepository.deletePhysicalAttributeByOwnerId(ownerId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void deleteByOwnerIds(List<Long> ownerIds) {
        menuAttributeRepository.deleteAttributeByOwnerIds(ownerIds);
    }
}
