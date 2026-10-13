package org.apollo.oauth.administration.sociallogin.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.shared.application.port.CurrentTenantProvider;
import org.apollo.oauth.administration.sociallogin.application.convert.ThirdLoginUserConvert;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserAccountDTO;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserAccountVO;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserDTO;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserSaveDTO;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserUpdateDTO;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserVO;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserValidDTO;
import org.apollo.oauth.administration.sociallogin.domain.repository.ThirdLoginUserBindingRepository;
import org.apollo.oauth.administration.sociallogin.domain.repository.ThirdLoginUserRepository;
import org.apollo.oauth.administration.sociallogin.infrastructure.entity.ThirdLoginUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 第三方登录用户服务实现。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Service
@RequiredArgsConstructor
public class ThirdLoginUserServiceImpl implements ThirdLoginUserService {

    private final ThirdLoginUserRepository thirdLoginUserRepository;
    private final ThirdLoginUserBindingRepository thirdLoginUserBindingRepository;
    private final CurrentTenantProvider currentTenantProvider;

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ThirdLoginUserVO> list(ThirdLoginUserDTO query) {
        ThirdLoginUserDTO filter = defaultQuery(query);
        return ThirdLoginUserConvert.INSTANCE.convertThirdLoginUserVoList(
                        thirdLoginUserRepository.list(queryWrapper(filter)))
                .stream().map(this::applyBindings).collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ThirdLoginUserVO getByParam(ThirdLoginUserDTO query) {
        ArgumentAssert.notNull(query, "三方登录用户查询条件不能为空");
        ArgumentAssert.notEmpty(query.getPlatform(), "第三方平台不能为空");
        ArgumentAssert.notEmpty(query.getMobile(), "第三方用户手机号不能为空");
        ThirdLoginUser user = thirdLoginUserRepository.getOne(queryWrapper(query).last("limit 1"));
        return applyBindings(ThirdLoginUserConvert.INSTANCE.convertThirdLoginUserVo(user));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Page<ThirdLoginUserVO> page(Page<ThirdLoginUser> page, ThirdLoginUserDTO query) {
        ThirdLoginUserDTO filter = defaultQuery(query);
        Page<ThirdLoginUser> entityPage = thirdLoginUserRepository.page(page, queryWrapper(filter));
        Page<ThirdLoginUserVO> result = new Page<>(entityPage.getCurrent(), entityPage.getSize(), entityPage.getTotal());
        result.setPages(entityPage.getPages());
        result.setRecords(ThirdLoginUserConvert.INSTANCE.convertThirdLoginUserVoList(entityPage.getRecords())
                .stream().map(this::applyBindings).collect(Collectors.toList()));
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Page<ThirdLoginUserAccountVO> pageAccounts(Page<ThirdLoginUserAccountVO> page,
                                                      ThirdLoginUserAccountDTO query) {
        ThirdLoginUserAccountDTO filter = query == null ? new ThirdLoginUserAccountDTO() : query;
        String contextTenantId = currentTenantProvider.currentTenantId();
        if (StringUtils.isNotBlank(contextTenantId)) {
            filter.setTenantId(contextTenantId);
        }
        ArgumentAssert.notEmpty(filter.getTenantId(), "租户上下文不能为空");
        return thirdLoginUserBindingRepository.pageAccounts(page, filter);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ThirdLoginUserVO getById(Long id) {
        ArgumentAssert.notNull(id, "三方登录用户ID不能为空");
        return applyBindings(ThirdLoginUserConvert.INSTANCE.convertThirdLoginUserVo(
                thirdLoginUserRepository.getById(id)));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ThirdLoginUserVO validAppByUser(ThirdLoginUserValidDTO query) {
        ArgumentAssert.notNull(query, "三方登录用户校验条件不能为空");
        ArgumentAssert.notEmpty(query.getPlatform(), "第三方平台不能为空");
        ArgumentAssert.notEmpty(query.getUserPhone(), "用户手机号不能为空");
        return applyBindings(ThirdLoginUserConvert.INSTANCE.convertThirdLoginUserVo(
                thirdLoginUserRepository.listByPlatformAndMobile(query.getPlatform(), query.getUserPhone())));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long save(ThirdLoginUserSaveDTO saveDto) {
        ArgumentAssert.notNull(saveDto, "三方登录用户保存数据不能为空");
        ArgumentAssert.notEmpty(saveDto.getPlatform(), "第三方平台不能为空");
        ArgumentAssert.notEmpty(saveDto.getBindings(), "三方登录入口绑定不能为空");
        ThirdLoginUser user = ThirdLoginUserConvert.INSTANCE.convertThirdLoginUser(saveDto);
        thirdLoginUserRepository.save(user);
        thirdLoginUserBindingRepository.replaceBindings(user.getId(), saveDto.getBindings());
        return user.getId();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long updateById(ThirdLoginUserUpdateDTO updateDto) {
        ArgumentAssert.notNull(updateDto, "三方登录用户更新数据不能为空");
        ArgumentAssert.notNull(updateDto.getId(), "三方登录用户ID不能为空");
        ThirdLoginUser user = ThirdLoginUserConvert.INSTANCE.convertThirdLoginUser(updateDto);
        thirdLoginUserRepository.updateById(user);
        return user.getId();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        ArgumentAssert.notNull(id, "三方登录用户ID不能为空");
        boolean removed = thirdLoginUserRepository.removeById(id);
        thirdLoginUserBindingRepository.removeByThirdLoginUserId(id);
        return removed;
    }

    private ThirdLoginUserVO applyBindings(ThirdLoginUserVO vo) {
        if (vo != null) {
            vo.setBindings(thirdLoginUserBindingRepository.toBindingModels(
                    thirdLoginUserBindingRepository.listByThirdLoginUserId(vo.getId())));
        }
        return vo;
    }

    private ThirdLoginUserDTO defaultQuery(ThirdLoginUserDTO query) {
        return query == null ? new ThirdLoginUserDTO() : query;
    }

    private LambdaQueryWrapper<ThirdLoginUser> queryWrapper(ThirdLoginUserDTO query) {
        LambdaQueryWrapper<ThirdLoginUser> wrapper = new LambdaQueryWrapper<>();
        eqIfPresent(wrapper, ThirdLoginUser::getPlatform, query.getPlatform());
        eqIfPresent(wrapper, ThirdLoginUser::getUuid, query.getUuid());
        eqIfPresent(wrapper, ThirdLoginUser::getMobile, query.getMobile());
        eqIfPresent(wrapper, ThirdLoginUser::getUserName, query.getUserName());
        eqIfPresent(wrapper, ThirdLoginUser::getNickName, query.getNickName());
        eqIfPresent(wrapper, ThirdLoginUser::getActiveStatus, query.getActiveStatus());
        if (CollectionUtils.isNotEmpty(query.getUserIdList())) {
            List<Long> thirdLoginUserIds = thirdLoginUserBindingRepository
                    .listThirdLoginUserIdsByUserIds(query.getUserIdList());
            wrapper.in(ThirdLoginUser::getId, thirdLoginUserIds.isEmpty()
                    ? Collections.singletonList(-1L) : thirdLoginUserIds);
        }
        return wrapper.orderByDesc(ThirdLoginUser::getCreatedAt);
    }

    private <T> void eqIfPresent(LambdaQueryWrapper<ThirdLoginUser> wrapper,
                                 SFunction<ThirdLoginUser, T> field,
                                 T value) {
        if (value instanceof String && StringUtils.isBlank((String) value)) {
            return;
        }
        if (value != null) {
            wrapper.eq(field, value);
        }
    }
}
