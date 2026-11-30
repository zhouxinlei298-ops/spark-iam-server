package com.github.sparkzxl.oauth.administration.principal.application.service.attribute;

import com.baomidou.mybatisplus.extension.service.IService;
import java.util.List;
import java.util.function.Function;
import com.github.sparkzxl.oauth.administration.principal.application.service.attribute.AbstractExtendedAttributeHandler;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserAttributeRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.UserAttribute;
import com.github.sparkzxl.oauth.administration.shared.domain.model.attribute.ExtendedAttribute;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 用户属性策略
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Component
public class UserAttributeHandler extends AbstractExtendedAttributeHandler<UserAttribute> {

    @Autowired
    private UserAttributeRepository userAttributeRepository;

    /**
     * {@inheritDoc}
     */
    @Override
    public String templateCode() {
        return "user";
    }

    @Override
    protected IService<UserAttribute> getAttributeRepository() {
        return userAttributeRepository;
    }

    @Override
    protected Function<UserAttribute, Long> ownerIdExtractor() {
        return UserAttribute::getUserId;
    }

    @Override
    protected String ownerIdColumn() {
        return "user_id";
    }

    @Override
    protected String fieldCodeOf(UserAttribute row) {
        return row.getFieldCode();
    }

    @Override
    protected String fieldValueOf(UserAttribute row) {
        return row.getFieldValue();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void saveAttribute(ExtendedAttribute extendedAttribute) {
        userAttributeRepository.saveAttributeBatch(extendedAttribute);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void deleteByOwnerId(Long ownerId) {
        userAttributeRepository.deleteAttributeByOwnerId(ownerId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void deletePhysicalByOwnerId(Long ownerId) {
        userAttributeRepository.deletePhysicalAttributeByOwnerId(ownerId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void deleteByOwnerIds(List<Long> ownerIds) {
        userAttributeRepository.deleteAttributeByOwnerIds(ownerIds);
    }
}
