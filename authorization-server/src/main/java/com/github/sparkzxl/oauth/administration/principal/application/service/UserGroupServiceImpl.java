package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import com.github.sparkzxl.oauth.administration.principal.application.convert.UserGroupConvert;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserGroupDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserGroupSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserGroupUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserGroupVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.UserGroupService;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserGroupRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.UserGroup;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 用户组 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-16
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserGroupServiceImpl implements UserGroupService {

    private final UserGroupRepository userGroupRepository;

    /**
     * 分页条件查询
     *
     * @param userGroupDto 用户组DTO对象
     * @param page 分页入参
     * @return Page<UserGroupVO>
     * @author zhouxinlei
     * @since 2023-08-16
     */
    @Override
    public Page<UserGroupVO> page(Page<UserGroup> page, UserGroupDTO userGroupDto) {
        queryPageCheck(userGroupDto);
        UserGroup userGroup = convertPageQueryUserGroup(userGroupDto);
        QueryWrapper<UserGroup> queryWrapper = new QueryWrapper<>(userGroup);
        buildPageQueryWrapper(userGroup, queryWrapper);
        Page<UserGroup> userGroupPage = userGroupRepository.page(page, queryWrapper);
        return enhancePageResult(convertUserGroupVoPage(userGroupPage));
    }

    /**
     * 分页条件检查
     *
     * @param userGroupDto 用户组DTO对象
     * @author zhouxinlei
     * @since 2023-08-16
     */
    private void queryPageCheck(UserGroupDTO userGroupDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param userGroupDto 用户组DTO对象
     * @return UserGroup
     * @author zhouxinlei
     * @since 2023-08-16
     */
    private UserGroup convertPageQueryUserGroup(UserGroupDTO userGroupDto) {
        return UserGroupConvert.INSTANCE.convertUserGroup(userGroupDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param userGroup 用户组
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2023-08-16
     */
    private void buildPageQueryWrapper(UserGroup userGroup, QueryWrapper<UserGroup> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param userGroupVoPage 分页显示VO
     * @return Page<UserGroup>
     * @author zhouxinlei
     * @since 2023-08-16
     */
    private Page<UserGroupVO> enhancePageResult(Page<UserGroupVO> userGroupVoPage) {
        if (CollectionUtils.isEmpty(userGroupVoPage.getRecords())) {
            return userGroupVoPage;
        }
        userGroupVoPage.getRecords().forEach(userGroupVO -> {
        });
        return userGroupVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<UserGroup>
     * @author zhouxinlei
     * @since 2023-08-16
     */
    private Page<UserGroupVO> convertUserGroupVoPage(Page<UserGroup> page) {
        return UserGroupConvert.INSTANCE.convertUserGroupVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param userGroupDto 用户组DTO对象
     * @return List<UserGroupVO>
     * @author zhouxinlei
     * @since 2023-08-16
     */
    @Override
    public List<UserGroupVO> list(UserGroupDTO userGroupDto) {
        queryListCheck(userGroupDto);
        UserGroup userGroup = convertUserGroupListQuery(userGroupDto);
        QueryWrapper<UserGroup> queryWrapper = new QueryWrapper<>(userGroup);
        buildListQueryWrapper(userGroup, queryWrapper);
        List<UserGroup> userGroupList = userGroupRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<UserGroupVO> userGroupVoList = convertUserGroupVoList(userGroupList);
        return enhanceListResult(userGroupVoList);
    }

    /**
     * 集合条件检查
     *
     * @param userGroupDto 用户组DTO对象
     * @author zhouxinlei
     * @since 2023-08-16
     */
    private void queryListCheck(UserGroupDTO userGroupDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param userGroupDto 用户组DTO对象
     * @return Page<UserGroup>
     * @author zhouxinlei
     * @since 2023-08-16
     */
    private UserGroup convertUserGroupListQuery(UserGroupDTO userGroupDto) {
        return UserGroupConvert.INSTANCE.convertUserGroup(userGroupDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param userGroup 用户组
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2023-08-16
     */
    private void buildListQueryWrapper(UserGroup userGroup, QueryWrapper<UserGroup> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param userGroupList 用户组列表
     * @return List<UserGroupVO>
     * @author zhouxinlei
     * @since 2023-08-16
     */
    public List<UserGroupVO> convertUserGroupVoList(List<UserGroup> userGroupList) {
        return UserGroupConvert.INSTANCE.convertUserGroupVoList(userGroupList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param userGroupVoList 用户组VO列表
     * @return List<UserGroup>
     * @author zhouxinlei
     * @since 2023-08-16
     */
    private List<UserGroupVO> enhanceListResult(List<UserGroupVO> userGroupVoList) {
        userGroupVoList.forEach(userGroupVO -> {
        });
        return userGroupVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return UserGroupVO
     * @author zhouxinlei
     * @since 2023-08-16
     */
    @Override
    public UserGroupVO getById(Long id) {
        UserGroup userGroup = userGroupRepository.getById(id);
        UserGroupVO userGroupVo = convertUserGroupVo(userGroup);
        return enhanceResult(userGroupVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param userGroup 用户组
     * @return UserGroupVO
     * @author zhouxinlei
     * @since 2023-08-16
     */
    private UserGroupVO convertUserGroupVo(UserGroup userGroup) {
        return UserGroupConvert.INSTANCE.convertUserGroupVo(userGroup);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param userGroupVO 用户组VO
     * @return UserGroup
     * @author zhouxinlei
     * @since 2023-08-16
     */
    private UserGroupVO enhanceResult(UserGroupVO userGroupVO) {
        return userGroupVO;
    }

    /**
     * 新增用户组
     *
     * @param userGroupSaveDto 用户组新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2023-08-16
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(UserGroupSaveDTO userGroupSaveDto) {
        saveCheck(userGroupSaveDto);
        UserGroup userGroup = convertUserGroupSaveModel(userGroupSaveDto);
        return userGroupRepository.save(userGroup);
    }

    /**
     * 保存检查
     *
     * @param userGroupSaveDto 用户组保存Dto
     * @author zhouxinlei
     * @since 2023-08-16
     */
    private void saveCheck(UserGroupSaveDTO userGroupSaveDto) {
        assertGroupCodeAvailable(userGroupSaveDto.getGroupCode(), null);
    }

    /**
     * 新增模型转换
     *
     * @param userGroupSaveDto 用户组保存Dto
     * @return UserGroup
     * @author zhouxinlei
     * @since 2023-08-16
     */
    private UserGroup convertUserGroupSaveModel(UserGroupSaveDTO userGroupSaveDto) {
        return UserGroupConvert.INSTANCE.convertUserGroup(userGroupSaveDto);
    }

    /**
     * 修改用户组
     *
     * @param userGroupUpdateDto 用户组修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2023-08-16
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(UserGroupUpdateDTO userGroupUpdateDto) {
        updateCheck(userGroupUpdateDto);
        UserGroup userGroup = convertUpdateUserGroupModel(userGroupUpdateDto);
        LambdaUpdateWrapper<UserGroup> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(userGroup, lambdaUpdateWrapper);
        return userGroupRepository.update(userGroup, lambdaUpdateWrapper);
    }

    /**
     * 更新检查
     *
     * @param userGroupUpdateDto 用户组更新对象
     * @author zhouxinlei
     * @since 2023-08-16
     */
    private void updateCheck(UserGroupUpdateDTO userGroupUpdateDto) {
        assertGroupCodeAvailable(userGroupUpdateDto.getGroupCode(), userGroupUpdateDto.getId());
    }

    /**
     * 校验用户组编码在当前租户内未被其他用户组占用。
     * 租户范围由租户拦截条件保证；排除自身以放行未变更编码的更新。
     *
     * @param groupCode    用户组编码参数
     * @param excludeGroupId 排除的用户组ID参数，更新场景传当前用户组
     * @author zhouxinlei
     * @since 2026-11-22
     */
    private void assertGroupCodeAvailable(String groupCode, Long excludeGroupId) {
        if (groupCode == null) {
            return;
        }
        LambdaQueryWrapper<UserGroup> queryWrapper = new LambdaQueryWrapper<UserGroup>()
                .eq(UserGroup::getGroupCode, groupCode)
                .ne(excludeGroupId != null, UserGroup::getId, excludeGroupId);
        long count = userGroupRepository.count(queryWrapper);
        ArgumentAssert.isFalse(count > 0, "用户组编码「" + groupCode + "」已存在");
    }

    /**
     * 构建修改条件
     *
     * @param userGroup 用户组
     * @param updateWrapper 更新Wrapper
     * @author zhouxinlei
     * @since 2023-08-16
     */
    private void buildUpdateWrapper(UserGroup userGroup, LambdaUpdateWrapper<UserGroup> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(UserGroup::getId, userGroup.getId());
    }

    /**
     * 修改模型转换
     *
     * @param userGroupUpdateDto 用户组更新对象
     * @return UserGroup
     * @author zhouxinlei
     * @since 2023-08-16
     */
    public UserGroup convertUpdateUserGroupModel(UserGroupUpdateDTO userGroupUpdateDto) {
        ArgumentAssert.notNull(userGroupUpdateDto.getId(), "ID不能为空");
        return UserGroupConvert.INSTANCE.convertUserGroup(userGroupUpdateDto);
    }

    /**
     * 删除
     *
     * @param id id
     * @return boolean
     * @author zhouxinlei
     * @since 2023-08-16
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        return userGroupRepository.removeById(id);
    }

}
