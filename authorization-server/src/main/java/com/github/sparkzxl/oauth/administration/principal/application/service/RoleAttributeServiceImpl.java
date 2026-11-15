package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.principal.application.convert.RoleAttributeConvert;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleAttributeDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleAttributeSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleAttributeUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleAttributeVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.RoleAttributeService;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.RoleAttributeRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RoleAttribute;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 角色属性 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-29
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RoleAttributeServiceImpl implements RoleAttributeService {

    private final RoleAttributeRepository roleAttributeRepository;

    /**
     * 分页条件查询
     *
     * @param roleAttributeDto 角色属性DTO对象
     * @param page 分页入参
     * @return Page<RoleAttributeVO>
     * @author zhouxinlei
     * @since 2023-08-29
     */
    @Override
    public Page<RoleAttributeVO> page(Page<RoleAttribute> page, RoleAttributeDTO roleAttributeDto) {
        queryPageCheck(roleAttributeDto);
        RoleAttribute roleAttribute = convertPageQueryRoleAttribute(roleAttributeDto);
        QueryWrapper<RoleAttribute> queryWrapper = new QueryWrapper<>(roleAttribute);
        buildPageQueryWrapper(roleAttribute, queryWrapper);
        Page<RoleAttribute> roleAttributePage = roleAttributeRepository.page(page, queryWrapper);
        return enhancePageResult(convertRoleAttributeVoPage(roleAttributePage));
    }

    /**
     * 分页条件检查
     *
     * @param roleAttributeDto 角色属性DTO对象
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private void queryPageCheck(RoleAttributeDTO roleAttributeDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param roleAttributeDto 角色属性DTO对象
     * @return RoleAttribute
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private RoleAttribute convertPageQueryRoleAttribute(RoleAttributeDTO roleAttributeDto) {
        return RoleAttributeConvert.INSTANCE.convertRoleAttribute(roleAttributeDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param roleAttribute 角色属性
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private void buildPageQueryWrapper(RoleAttribute roleAttribute, QueryWrapper<RoleAttribute> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param roleAttributeVoPage 分页显示VO
     * @return Page<RoleAttribute>
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private Page<RoleAttributeVO> enhancePageResult(Page<RoleAttributeVO> roleAttributeVoPage) {
        roleAttributeVoPage.getRecords().forEach(roleAttributeVO -> {
        });
        return roleAttributeVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<RoleAttribute>
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private Page<RoleAttributeVO> convertRoleAttributeVoPage(Page<RoleAttribute> page) {
        return RoleAttributeConvert.INSTANCE.convertRoleAttributeVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param roleAttributeDto 角色属性DTO对象
     * @return List<RoleAttributeVO>
     * @author zhouxinlei
     * @since 2023-08-29
     */
    @Override
    public List<RoleAttributeVO> list(RoleAttributeDTO roleAttributeDto) {
        queryListCheck(roleAttributeDto);
        RoleAttribute roleAttribute = convertRoleAttributeListQuery(roleAttributeDto);
        QueryWrapper<RoleAttribute> queryWrapper = new QueryWrapper<>(roleAttribute);
        buildListQueryWrapper(roleAttribute, queryWrapper);
        List<RoleAttribute> roleAttributeList = roleAttributeRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<RoleAttributeVO> roleAttributeVoList = convertRoleAttributeVoList(roleAttributeList);
        return enhanceListResult(roleAttributeVoList);
    }

    /**
     * 集合条件检查
     *
     * @param roleAttributeDto 角色属性DTO对象
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private void queryListCheck(RoleAttributeDTO roleAttributeDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param roleAttributeDto 角色属性DTO对象
     * @return Page<RoleAttribute>
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private RoleAttribute convertRoleAttributeListQuery(RoleAttributeDTO roleAttributeDto) {
        return RoleAttributeConvert.INSTANCE.convertRoleAttribute(roleAttributeDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param roleAttribute 角色属性
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private void buildListQueryWrapper(RoleAttribute roleAttribute, QueryWrapper<RoleAttribute> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param roleAttributeList 角色属性列表
     * @return List<RoleAttributeVO>
     * @author zhouxinlei
     * @since 2023-08-29
     */
    public List<RoleAttributeVO> convertRoleAttributeVoList(List<RoleAttribute> roleAttributeList) {
        return RoleAttributeConvert.INSTANCE.convertRoleAttributeVoList(roleAttributeList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param roleAttributeVoList 角色属性VO列表
     * @return List<RoleAttribute>
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private List<RoleAttributeVO> enhanceListResult(List<RoleAttributeVO> roleAttributeVoList) {
        roleAttributeVoList.forEach(roleAttributeVO -> {
        });
        return roleAttributeVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return RoleAttributeVO
     * @author zhouxinlei
     * @since 2023-08-29
     */
    @Override
    public RoleAttributeVO getById(Long id) {
        RoleAttribute roleAttribute = roleAttributeRepository.getById(id);
        RoleAttributeVO roleAttributeVo = convertRoleAttributeVo(roleAttribute);
        return enhanceResult(roleAttributeVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param roleAttribute 角色属性
     * @return RoleAttributeVO
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private RoleAttributeVO convertRoleAttributeVo(RoleAttribute roleAttribute) {
        return RoleAttributeConvert.INSTANCE.convertRoleAttributeVo(roleAttribute);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param roleAttributeVO 角色属性VO
     * @return RoleAttribute
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private RoleAttributeVO enhanceResult(RoleAttributeVO roleAttributeVO) {
        return roleAttributeVO;
    }

    /**
     * 新增角色属性
     *
     * @param roleAttributeSaveDto 角色属性新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2023-08-29
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(RoleAttributeSaveDTO roleAttributeSaveDto) {
        saveCheck(roleAttributeSaveDto);
        RoleAttribute roleAttribute = convertRoleAttributeSaveModel(roleAttributeSaveDto);
        return roleAttributeRepository.save(roleAttribute);
    }

    /**
     * 保存检查
     *
     * @param roleAttributeSaveDto 角色属性保存Dto
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private void saveCheck(RoleAttributeSaveDTO roleAttributeSaveDto) {

    }

    /**
     * 新增模型转换
     *
     * @param roleAttributeSaveDto 角色属性保存Dto
     * @return RoleAttribute
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private RoleAttribute convertRoleAttributeSaveModel(RoleAttributeSaveDTO roleAttributeSaveDto) {
        return RoleAttributeConvert.INSTANCE.convertRoleAttribute(roleAttributeSaveDto);
    }

    /**
     * 修改角色属性
     *
     * @param roleAttributeUpdateDto 角色属性修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2023-08-29
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(RoleAttributeUpdateDTO roleAttributeUpdateDto) {
        updateCheck(roleAttributeUpdateDto);
        RoleAttribute roleAttribute = convertUpdateRoleAttributeModel(roleAttributeUpdateDto);
        LambdaUpdateWrapper<RoleAttribute> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(roleAttribute, lambdaUpdateWrapper);
        return roleAttributeRepository.update(roleAttribute, lambdaUpdateWrapper);
    }

    /**
     * 更新检查
     *
     * @param roleAttributeUpdateDto 角色属性更新对象
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private void updateCheck(RoleAttributeUpdateDTO roleAttributeUpdateDto) {

    }

    /**
     * 构建修改条件
     *
     * @param roleAttribute 角色属性
     * @param updateWrapper 更新Wrapper
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private void buildUpdateWrapper(RoleAttribute roleAttribute, LambdaUpdateWrapper<RoleAttribute> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(RoleAttribute::getId, roleAttribute.getId());
    }

    /**
     * 修改模型转换
     *
     * @param roleAttributeUpdateDto 角色属性更新对象
     * @return RoleAttribute
     * @author zhouxinlei
     * @since 2023-08-29
     */
    public RoleAttribute convertUpdateRoleAttributeModel(RoleAttributeUpdateDTO roleAttributeUpdateDto) {
        ArgumentAssert.notNull(roleAttributeUpdateDto.getId(), "ID不能为空");
        return RoleAttributeConvert.INSTANCE.convertRoleAttribute(roleAttributeUpdateDto);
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
        return roleAttributeRepository.removeById(id);
    }
}
