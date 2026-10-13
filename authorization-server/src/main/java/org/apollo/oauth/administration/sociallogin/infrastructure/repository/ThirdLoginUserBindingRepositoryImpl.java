package org.apollo.oauth.administration.sociallogin.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.apache.commons.collections4.CollectionUtils;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserAccountDTO;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserAccountVO;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserBindingDTO;
import org.apollo.oauth.administration.sociallogin.domain.repository.ThirdLoginUserBindingRepository;
import org.apollo.oauth.administration.sociallogin.infrastructure.entity.ThirdLoginUserBinding;
import org.apollo.oauth.administration.sociallogin.infrastructure.mapper.ThirdLoginUserBindingMapper;
import org.springframework.stereotype.Repository;

/**
 * 第三方登录用户绑定仓储实现。
 *
 * @author zhouxinlei
 * @since 2026-08-16
 */
@Repository
public class ThirdLoginUserBindingRepositoryImpl
        extends ServiceImpl<ThirdLoginUserBindingMapper, ThirdLoginUserBinding>
        implements ThirdLoginUserBindingRepository {

    /**
     * {@inheritDoc}
     */
    @Override
    public void replaceBindings(Long thirdLoginUserId, List<ThirdLoginUserBindingDTO> bindings) {
        removeByThirdLoginUserId(thirdLoginUserId);
        if (CollectionUtils.isEmpty(bindings)) {
            return;
        }
        Set<String> callbackIds = new HashSet<>();
        List<ThirdLoginUserBinding> entities = new ArrayList<>(bindings.size());
        for (ThirdLoginUserBindingDTO binding : bindings) {
            if (binding == null || isBlank(binding.getCallbackId()) || binding.getUserId() == null) {
                throw new IllegalArgumentException("三方登录入口绑定数据不完整");
            }
            if (!callbackIds.add(binding.getCallbackId())) {
                throw new IllegalArgumentException("同一三方登录入口只能绑定一个业务用户");
            }
            entities.add(new ThirdLoginUserBinding()
                    .setThirdLoginUserId(thirdLoginUserId)
                    .setCallbackId(binding.getCallbackId())
                    .setUserId(binding.getUserId()));
        }
        saveBatch(entities);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ThirdLoginUserBinding> listByThirdLoginUserId(Long thirdLoginUserId) {
        if (thirdLoginUserId == null) {
            return new ArrayList<>();
        }
        return list(new LambdaQueryWrapper<ThirdLoginUserBinding>()
                .eq(ThirdLoginUserBinding::getThirdLoginUserId, thirdLoginUserId)
                .orderByAsc(ThirdLoginUserBinding::getId));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Page<ThirdLoginUserAccountVO> pageAccounts(Page<ThirdLoginUserAccountVO> page,
                                                      ThirdLoginUserAccountDTO query) {
        return baseMapper.pageAccounts(page, query);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void removeByThirdLoginUserId(Long thirdLoginUserId) {
        if (thirdLoginUserId != null) {
            remove(new LambdaQueryWrapper<ThirdLoginUserBinding>()
                    .eq(ThirdLoginUserBinding::getThirdLoginUserId, thirdLoginUserId));
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ThirdLoginUserBindingDTO> toBindingModels(List<ThirdLoginUserBinding> bindings) {
        if (CollectionUtils.isEmpty(bindings)) {
            return new ArrayList<>();
        }
        List<ThirdLoginUserBindingDTO> result = new ArrayList<>(bindings.size());
        for (ThirdLoginUserBinding binding : bindings) {
            result.add(new ThirdLoginUserBindingDTO()
                    .setId(binding.getId())
                    .setCallbackId(binding.getCallbackId())
                    .setUserId(binding.getUserId()));
        }
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Long> listThirdLoginUserIdsByUserIds(List<Long> userIds) {
        if (CollectionUtils.isEmpty(userIds)) {
            return new ArrayList<>();
        }
        return list(new LambdaQueryWrapper<ThirdLoginUserBinding>()
                .in(ThirdLoginUserBinding::getUserId, userIds))
                .stream()
                .map(ThirdLoginUserBinding::getThirdLoginUserId)
                .distinct()
                .collect(java.util.stream.Collectors.toList());
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
