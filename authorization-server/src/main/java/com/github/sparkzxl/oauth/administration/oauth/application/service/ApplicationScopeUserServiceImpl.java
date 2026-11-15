package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.google.common.collect.Lists;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.oauth.application.convert.ApplicationScopeUserConvert;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationScopeUserDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationScopeUserSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationScopeUserVO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.RestrictLoginVO;
import com.github.sparkzxl.oauth.administration.oauth.application.service.ApplicationScopeUserService;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationScopeUserRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClient;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationScopeUser;
import com.github.sparkzxl.oauth.administration.oauth.application.port.UserSummarySnapshotPort;
import com.github.sparkzxl.oauth.administration.oauth.application.model.UserSummarySnapshot;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 应用授权用户 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-03-27
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ApplicationScopeUserServiceImpl implements ApplicationScopeUserService {

    private final ApplicationScopeUserRepository applicationScopeUserRepository;
    private final UserSummarySnapshotPort userSummarySnapshotPort;
    private final ApplicationClientRepository applicationClientRepository;
    private final ApplicationRepository applicationRepository;
    private final CurrentTenantProvider currentTenantProvider;

    /**
     * 分页条件查询
     *
     * @param applicationScopeUserDto 应用授权用户DTO对象
     * @param page 分页入参
     * @return Page<ApplicationScopeUserVO>
     * @author zhouxinlei
     * @since 2025-03-27
     */
    @Override
    public Page<ApplicationScopeUserVO> page(Page<ApplicationScopeUser> page, ApplicationScopeUserDTO applicationScopeUserDto) {
        queryPageCheck(applicationScopeUserDto);
        ApplicationScopeUser applicationScopeUser = convertPageQueryApplicationScopeUser(applicationScopeUserDto);
        QueryWrapper<ApplicationScopeUser> queryWrapper = new QueryWrapper<>(applicationScopeUser);
        buildPageQueryWrapper(applicationScopeUser, queryWrapper);
        Page<ApplicationScopeUser> applicationScopeUserPage = applicationScopeUserRepository.page(page, queryWrapper);
        return enhancePageResult(convertApplicationScopeUserVoPage(applicationScopeUserPage));
    }

    /**
     * 分页条件检查
     *
     * @param applicationScopeUserDto 应用授权用户DTO对象
     * @author zhouxinlei
     * @since 2025-03-27
     */
    private void queryPageCheck(ApplicationScopeUserDTO applicationScopeUserDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param applicationScopeUserDto 应用授权用户DTO对象
     * @return ApplicationScopeUser
     * @author zhouxinlei
     * @since 2025-03-27
     */
    private ApplicationScopeUser convertPageQueryApplicationScopeUser(ApplicationScopeUserDTO applicationScopeUserDto) {
        return ApplicationScopeUserConvert.INSTANCE.convertApplicationScopeUser(applicationScopeUserDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param applicationScopeUser 应用授权用户
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2025-03-27
     */
    private void buildPageQueryWrapper(ApplicationScopeUser applicationScopeUser, QueryWrapper<ApplicationScopeUser> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param applicationScopeUserVoPage 分页显示VO
     * @return Page<ApplicationScopeUser>
     * @author zhouxinlei
     * @since 2025-03-27
     */
    private Page<ApplicationScopeUserVO> enhancePageResult(Page<ApplicationScopeUserVO> applicationScopeUserVoPage) {
        applicationScopeUserVoPage.getRecords().forEach(applicationScopeUserVO -> {
        });
        return applicationScopeUserVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<ApplicationScopeUser>
     * @author zhouxinlei
     * @since 2025-03-27
     */
    private Page<ApplicationScopeUserVO> convertApplicationScopeUserVoPage(Page<ApplicationScopeUser> page) {
        return ApplicationScopeUserConvert.INSTANCE.convertApplicationScopeUserVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param applicationScopeUserDto 应用授权用户DTO对象
     * @return List<ApplicationScopeUserVO>
     * @author zhouxinlei
     * @since 2025-03-27
     */
    @Override
    public List<ApplicationScopeUserVO> list(ApplicationScopeUserDTO applicationScopeUserDto) {
        queryListCheck(applicationScopeUserDto);
        ApplicationScopeUser applicationScopeUser = convertApplicationScopeUserListQuery(applicationScopeUserDto);
        QueryWrapper<ApplicationScopeUser> queryWrapper = new QueryWrapper<>(applicationScopeUser);
        buildListQueryWrapper(applicationScopeUser, queryWrapper);
        List<ApplicationScopeUser> applicationScopeUserList = applicationScopeUserRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<ApplicationScopeUserVO> applicationScopeUserVoList = convertApplicationScopeUserVoList(applicationScopeUserList);
        return enhanceListResult(applicationScopeUserVoList);
    }

    /**
     * 集合条件检查
     *
     * @param applicationScopeUserDto 应用授权用户DTO对象
     * @author zhouxinlei
     * @since 2025-03-27
     */
    private void queryListCheck(ApplicationScopeUserDTO applicationScopeUserDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param applicationScopeUserDto 应用授权用户DTO对象
     * @return Page<ApplicationScopeUser>
     * @author zhouxinlei
     * @since 2025-03-27
     */
    private ApplicationScopeUser convertApplicationScopeUserListQuery(ApplicationScopeUserDTO applicationScopeUserDto) {
        return ApplicationScopeUserConvert.INSTANCE.convertApplicationScopeUser(applicationScopeUserDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param applicationScopeUser 应用授权用户
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2025-03-27
     */
    private void buildListQueryWrapper(ApplicationScopeUser applicationScopeUser, QueryWrapper<ApplicationScopeUser> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param applicationScopeUserList 应用授权用户列表
     * @return List<ApplicationScopeUserVO>
     * @author zhouxinlei
     * @since 2025-03-27
     */
    public List<ApplicationScopeUserVO> convertApplicationScopeUserVoList(List<ApplicationScopeUser> applicationScopeUserList) {
        return ApplicationScopeUserConvert.INSTANCE.convertApplicationScopeUserVoList(applicationScopeUserList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param applicationScopeUserVoList 应用授权用户VO列表
     * @return List<ApplicationScopeUser>
     * @author zhouxinlei
     * @since 2025-03-27
     */
    private List<ApplicationScopeUserVO> enhanceListResult(List<ApplicationScopeUserVO> applicationScopeUserVoList) {
        applicationScopeUserVoList.forEach(applicationScopeUserVO -> {
        });
        return applicationScopeUserVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return ApplicationScopeUserVO
     * @author zhouxinlei
     * @since 2025-03-27
     */
    @Override
    public ApplicationScopeUserVO getById(Long id) {
        ApplicationScopeUser applicationScopeUser = applicationScopeUserRepository.getById(id);
        ApplicationScopeUserVO applicationScopeUserVo = convertApplicationScopeUserVo(applicationScopeUser);
        return enhanceResult(applicationScopeUserVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param applicationScopeUser 应用授权用户
     * @return ApplicationScopeUserVO
     * @author zhouxinlei
     * @since 2025-03-27
     */
    private ApplicationScopeUserVO convertApplicationScopeUserVo(ApplicationScopeUser applicationScopeUser) {
        return ApplicationScopeUserConvert.INSTANCE.convertApplicationScopeUserVo(applicationScopeUser);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param applicationScopeUserVO 应用授权用户VO
     * @return ApplicationScopeUser
     * @author zhouxinlei
     * @since 2025-03-27
     */
    private ApplicationScopeUserVO enhanceResult(ApplicationScopeUserVO applicationScopeUserVO) {
        return applicationScopeUserVO;
    }

    /**
     * 新增应用授权用户
     *
     * @param applicationScopeUserSaveDto 应用授权用户新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2025-03-27
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(ApplicationScopeUserSaveDTO applicationScopeUserSaveDto) {
        Application application = applicationRepository.getByAppId(applicationScopeUserSaveDto.getAppId());
        ArgumentAssert.notNull(application, "应用不存在");
        ArgumentAssert.notBlank(application.getTenantId(), "应用租户不能为空");
        String requestTenantId = currentTenantProvider.currentTenantId();
        ArgumentAssert.isTrue(StringUtils.isBlank(requestTenantId)
                        || StringUtils.equals(requestTenantId, application.getTenantId()),
                "无权操作其他租户的应用授权准入名单");
        Set<Long> userIds = new LinkedHashSet<>(applicationScopeUserSaveDto.getUserIdList());
        ArgumentAssert.isTrue(!userIds.contains(null), "用户ID不能为空");
        List<UserSummarySnapshot> userList = userSummarySnapshotPort.listByIds(userIds);
        ArgumentAssert.isTrue(userList.size() == userIds.size(), "存在不属于应用租户的用户");
        Map<Long, UserSummarySnapshot> userMap = userList.stream().collect(Collectors.toMap(UserSummarySnapshot::getId, k -> k));
        List<ApplicationScopeUser> applicationScopeUserList = Lists.newArrayList();
        for (Long userId : userIds) {
            ApplicationScopeUser applicationScopeUser = new ApplicationScopeUser();
            applicationScopeUser.setTenantId(application.getTenantId());
            applicationScopeUser.setAppId(applicationScopeUserSaveDto.getAppId());
            UserSummarySnapshot user = userMap.get(userId);
            applicationScopeUser.setUserId(userId);
            applicationScopeUser.setUsername(user.getUsername());
            applicationScopeUser.setName(user.getName());
            applicationScopeUserList.add(applicationScopeUser);
        }
        return applicationScopeUserRepository.saveBatch(applicationScopeUserList);
    }

    /**
     * 删除
     *
     * @param id id
     * @return boolean
     * @author zhouxinlei
     * @since 2025-03-27
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        return applicationScopeUserRepository.removeById(id);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RestrictLoginVO checkUserRestrictLogin(String appId, String username) {
        RestrictLoginVO restrictLoginVo = new RestrictLoginVO();
        restrictLoginVo.setAllowLogin(false);
        Application application = applicationRepository.getByAppId(appId);
        if (application == null || org.apache.commons.lang3.StringUtils.isBlank(application.getTenantId())) {
            return restrictLoginVo;
        }
        ApplicationClient applicationClient = applicationClientRepository.getByAppId(appId);
        if (applicationClient == null
                || !org.apache.commons.lang3.StringUtils.equals(application.getTenantId(), applicationClient.getTenantId())) {
            return restrictLoginVo;
        }
        if (Boolean.TRUE.equals(applicationClient.getIsRestrictLogin())) {
            UserSummarySnapshot user = userSummarySnapshotPort.getByTenantIdAndUsername(application.getTenantId(), username);
            if (user == null || !org.apache.commons.lang3.StringUtils.equals(application.getTenantId(), user.getTenantId())) {
                return restrictLoginVo;
            }
            LambdaQueryWrapper<ApplicationScopeUser> scopeUserLambdaQueryWrapper = new LambdaQueryWrapper<ApplicationScopeUser>()
                    .eq(ApplicationScopeUser::getTenantId, application.getTenantId())
                    .eq(ApplicationScopeUser::getAppId, appId)
                    .eq(ApplicationScopeUser::getUserId, user.getId());
            long count = applicationScopeUserRepository.count(scopeUserLambdaQueryWrapper);
            restrictLoginVo.setAllowLogin(count > 0);
        } else {
            restrictLoginVo.setAllowLogin(true);
        }
        return restrictLoginVo;
    }
}
