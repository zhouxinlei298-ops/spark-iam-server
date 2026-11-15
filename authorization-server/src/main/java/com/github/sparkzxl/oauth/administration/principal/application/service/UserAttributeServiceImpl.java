package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.principal.application.convert.UserAttributeConvert;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserAttributeDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserAttributeSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserAttributeUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserAttributeVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.UserAttributeService;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserAttributeRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.UserAttribute;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 用户属性 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-29
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserAttributeServiceImpl implements UserAttributeService {

    private final UserAttributeRepository userAttributeRepository;

    /**
     * 分页条件查询
     *
     * @param userAttributeDto 用户属性DTO对象
     * @param page 分页入参
     * @return Page<UserAttributeVO>
     * @author zhouxinlei
     * @since 2023-08-29
     */
    @Override
    public Page<UserAttributeVO> page(Page<UserAttribute> page, UserAttributeDTO userAttributeDto) {
        queryPageCheck(userAttributeDto);
        UserAttribute userAttribute = convertPageQueryUserAttribute(userAttributeDto);
        QueryWrapper<UserAttribute> queryWrapper = new QueryWrapper<>(userAttribute);
        buildPageQueryWrapper(userAttribute, queryWrapper);
        Page<UserAttribute> userAttributePage = userAttributeRepository.page(page, queryWrapper);
        return enhancePageResult(convertUserAttributeVoPage(userAttributePage));
    }

    /**
     * 分页条件检查
     *
     * @param userAttributeDto 用户属性DTO对象
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private void queryPageCheck(UserAttributeDTO userAttributeDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param userAttributeDto 用户属性DTO对象
     * @return UserAttribute
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private UserAttribute convertPageQueryUserAttribute(UserAttributeDTO userAttributeDto) {
        return UserAttributeConvert.INSTANCE.convertUserAttribute(userAttributeDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param userAttribute 用户属性
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private void buildPageQueryWrapper(UserAttribute userAttribute, QueryWrapper<UserAttribute> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param userAttributeVoPage 分页显示VO
     * @return Page<UserAttribute>
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private Page<UserAttributeVO> enhancePageResult(Page<UserAttributeVO> userAttributeVoPage) {
        userAttributeVoPage.getRecords().forEach(userAttributeVO -> {
        });
        return userAttributeVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<UserAttribute>
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private Page<UserAttributeVO> convertUserAttributeVoPage(Page<UserAttribute> page) {
        return UserAttributeConvert.INSTANCE.convertUserAttributeVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param userAttributeDto 用户属性DTO对象
     * @return List<UserAttributeVO>
     * @author zhouxinlei
     * @since 2023-08-29
     */
    @Override
    public List<UserAttributeVO> list(UserAttributeDTO userAttributeDto) {
        queryListCheck(userAttributeDto);
        UserAttribute userAttribute = convertUserAttributeListQuery(userAttributeDto);
        QueryWrapper<UserAttribute> queryWrapper = new QueryWrapper<>(userAttribute);
        buildListQueryWrapper(userAttribute, queryWrapper);
        List<UserAttribute> userAttributeList = userAttributeRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<UserAttributeVO> userAttributeVoList = convertUserAttributeVoList(userAttributeList);
        return enhanceListResult(userAttributeVoList);
    }

    /**
     * 集合条件检查
     *
     * @param userAttributeDto 用户属性DTO对象
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private void queryListCheck(UserAttributeDTO userAttributeDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param userAttributeDto 用户属性DTO对象
     * @return Page<UserAttribute>
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private UserAttribute convertUserAttributeListQuery(UserAttributeDTO userAttributeDto) {
        return UserAttributeConvert.INSTANCE.convertUserAttribute(userAttributeDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param userAttribute 用户属性
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private void buildListQueryWrapper(UserAttribute userAttribute, QueryWrapper<UserAttribute> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param userAttributeList 用户属性列表
     * @return List<UserAttributeVO>
     * @author zhouxinlei
     * @since 2023-08-29
     */
    public List<UserAttributeVO> convertUserAttributeVoList(List<UserAttribute> userAttributeList) {
        return UserAttributeConvert.INSTANCE.convertUserAttributeVoList(userAttributeList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param userAttributeVoList 用户属性VO列表
     * @return List<UserAttribute>
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private List<UserAttributeVO> enhanceListResult(List<UserAttributeVO> userAttributeVoList) {
        userAttributeVoList.forEach(userAttributeVO -> {
        });
        return userAttributeVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return UserAttributeVO
     * @author zhouxinlei
     * @since 2023-08-29
     */
    @Override
    public UserAttributeVO getById(Long id) {
        UserAttribute userAttribute = userAttributeRepository.getById(id);
        UserAttributeVO userAttributeVo = convertUserAttributeVo(userAttribute);
        return enhanceResult(userAttributeVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param userAttribute 用户属性
     * @return UserAttributeVO
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private UserAttributeVO convertUserAttributeVo(UserAttribute userAttribute) {
        return UserAttributeConvert.INSTANCE.convertUserAttributeVo(userAttribute);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param userAttributeVO 用户属性VO
     * @return UserAttribute
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private UserAttributeVO enhanceResult(UserAttributeVO userAttributeVO) {
        return userAttributeVO;
    }

    /**
     * 新增用户属性
     *
     * @param userAttributeSaveDto 用户属性新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2023-08-29
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(UserAttributeSaveDTO userAttributeSaveDto) {
        saveCheck(userAttributeSaveDto);
        UserAttribute userAttribute = convertUserAttributeSaveModel(userAttributeSaveDto);
        return userAttributeRepository.save(userAttribute);
    }

    /**
     * 保存检查
     *
     * @param userAttributeSaveDto 用户属性保存Dto
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private void saveCheck(UserAttributeSaveDTO userAttributeSaveDto) {

    }

    /**
     * 新增模型转换
     *
     * @param userAttributeSaveDto 用户属性保存Dto
     * @return UserAttribute
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private UserAttribute convertUserAttributeSaveModel(UserAttributeSaveDTO userAttributeSaveDto) {
        return UserAttributeConvert.INSTANCE.convertUserAttribute(userAttributeSaveDto);
    }

    /**
     * 修改用户属性
     *
     * @param userAttributeUpdateDto 用户属性修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2023-08-29
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(UserAttributeUpdateDTO userAttributeUpdateDto) {
        updateCheck(userAttributeUpdateDto);
        UserAttribute userAttribute = convertUpdateUserAttributeModel(userAttributeUpdateDto);
        LambdaUpdateWrapper<UserAttribute> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(userAttribute, lambdaUpdateWrapper);
        return userAttributeRepository.update(userAttribute, lambdaUpdateWrapper);
    }

    /**
     * 更新检查
     *
     * @param userAttributeUpdateDto 用户属性更新对象
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private void updateCheck(UserAttributeUpdateDTO userAttributeUpdateDto) {

    }

    /**
     * 构建修改条件
     *
     * @param userAttribute 用户属性
     * @param updateWrapper 更新Wrapper
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private void buildUpdateWrapper(UserAttribute userAttribute, LambdaUpdateWrapper<UserAttribute> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(UserAttribute::getId, userAttribute.getId());
    }

    /**
     * 修改模型转换
     *
     * @param userAttributeUpdateDto 用户属性更新对象
     * @return UserAttribute
     * @author zhouxinlei
     * @since 2023-08-29
     */
    public UserAttribute convertUpdateUserAttributeModel(UserAttributeUpdateDTO userAttributeUpdateDto) {
        ArgumentAssert.notNull(userAttributeUpdateDto.getId(), "ID不能为空");
        return UserAttributeConvert.INSTANCE.convertUserAttribute(userAttributeUpdateDto);
    }

    /**
     * 删除
     *
     * @param id id
     * @return boolean
     * @author zhouxinlei
     * @since 2023-08-29
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        return userAttributeRepository.removeById(id);
    }

}
