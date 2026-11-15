package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.principal.application.convert.MenuAttributeConvert;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuAttributeDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuAttributeSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuAttributeUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuAttributeVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.MenuAttributeService;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.MenuAttributeRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.MenuAttribute;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 菜单属性 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-29
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MenuAttributeServiceImpl implements MenuAttributeService {

    private final MenuAttributeRepository menuAttributeRepository;

    /**
     * 分页条件查询
     *
     * @param menuAttributeDto 菜单属性DTO对象
     * @param page 分页入参
     * @return Page<MenuAttributeVO>
     * @author zhouxinlei
     * @since 2023-08-29
     */
    @Override
    public Page<MenuAttributeVO> page(Page<MenuAttribute> page, MenuAttributeDTO menuAttributeDto) {
        queryPageCheck(menuAttributeDto);
        MenuAttribute menuAttribute = convertPageQueryMenuAttribute(menuAttributeDto);
        QueryWrapper<MenuAttribute> queryWrapper = new QueryWrapper<>(menuAttribute);
        buildPageQueryWrapper(menuAttribute, queryWrapper);
        Page<MenuAttribute> menuAttributePage = menuAttributeRepository.page(page, queryWrapper);
        return enhancePageResult(convertMenuAttributeVoPage(menuAttributePage));
    }

    /**
     * 分页条件检查
     *
     * @param menuAttributeDto 菜单属性DTO对象
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private void queryPageCheck(MenuAttributeDTO menuAttributeDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param menuAttributeDto 菜单属性DTO对象
     * @return MenuAttribute
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private MenuAttribute convertPageQueryMenuAttribute(MenuAttributeDTO menuAttributeDto) {
        return MenuAttributeConvert.INSTANCE.convertMenuAttribute(menuAttributeDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param menuAttribute 菜单属性
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private void buildPageQueryWrapper(MenuAttribute menuAttribute, QueryWrapper<MenuAttribute> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param menuAttributeVoPage 分页显示VO
     * @return Page<MenuAttribute>
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private Page<MenuAttributeVO> enhancePageResult(Page<MenuAttributeVO> menuAttributeVoPage) {
        menuAttributeVoPage.getRecords().forEach(menuAttributeVO -> {
        });
        return menuAttributeVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<MenuAttribute>
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private Page<MenuAttributeVO> convertMenuAttributeVoPage(Page<MenuAttribute> page) {
        return MenuAttributeConvert.INSTANCE.convertMenuAttributeVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param menuAttributeDto 菜单属性DTO对象
     * @return List<MenuAttributeVO>
     * @author zhouxinlei
     * @since 2023-08-29
     */
    @Override
    public List<MenuAttributeVO> list(MenuAttributeDTO menuAttributeDto) {
        queryListCheck(menuAttributeDto);
        MenuAttribute menuAttribute = convertMenuAttributeListQuery(menuAttributeDto);
        QueryWrapper<MenuAttribute> queryWrapper = new QueryWrapper<>(menuAttribute);
        buildListQueryWrapper(menuAttribute, queryWrapper);
        List<MenuAttribute> menuAttributeList = menuAttributeRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<MenuAttributeVO> menuAttributeVoList = convertMenuAttributeVoList(menuAttributeList);
        return enhanceListResult(menuAttributeVoList);
    }

    /**
     * 集合条件检查
     *
     * @param menuAttributeDto 菜单属性DTO对象
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private void queryListCheck(MenuAttributeDTO menuAttributeDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param menuAttributeDto 菜单属性DTO对象
     * @return Page<MenuAttribute>
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private MenuAttribute convertMenuAttributeListQuery(MenuAttributeDTO menuAttributeDto) {
        return MenuAttributeConvert.INSTANCE.convertMenuAttribute(menuAttributeDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param menuAttribute 菜单属性
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private void buildListQueryWrapper(MenuAttribute menuAttribute, QueryWrapper<MenuAttribute> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param menuAttributeList 菜单属性列表
     * @return List<MenuAttributeVO>
     * @author zhouxinlei
     * @since 2023-08-29
     */
    public List<MenuAttributeVO> convertMenuAttributeVoList(List<MenuAttribute> menuAttributeList) {
        return MenuAttributeConvert.INSTANCE.convertMenuAttributeVoList(menuAttributeList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param menuAttributeVoList 菜单属性VO列表
     * @return List<MenuAttribute>
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private List<MenuAttributeVO> enhanceListResult(List<MenuAttributeVO> menuAttributeVoList) {
        menuAttributeVoList.forEach(menuAttributeVO -> {
        });
        return menuAttributeVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return MenuAttributeVO
     * @author zhouxinlei
     * @since 2023-08-29
     */
    @Override
    public MenuAttributeVO getById(Long id) {
        MenuAttribute menuAttribute = menuAttributeRepository.getById(id);
        MenuAttributeVO menuAttributeVo = convertMenuAttributeVo(menuAttribute);
        return enhanceResult(menuAttributeVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param menuAttribute 菜单属性
     * @return MenuAttributeVO
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private MenuAttributeVO convertMenuAttributeVo(MenuAttribute menuAttribute) {
        return MenuAttributeConvert.INSTANCE.convertMenuAttributeVo(menuAttribute);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param menuAttributeVO 菜单属性VO
     * @return MenuAttribute
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private MenuAttributeVO enhanceResult(MenuAttributeVO menuAttributeVO) {
        return menuAttributeVO;
    }

    /**
     * 新增菜单属性
     *
     * @param menuAttributeSaveDto 菜单属性新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2023-08-29
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(MenuAttributeSaveDTO menuAttributeSaveDto) {
        saveCheck(menuAttributeSaveDto);
        MenuAttribute menuAttribute = convertMenuAttributeSaveModel(menuAttributeSaveDto);
        return menuAttributeRepository.save(menuAttribute);
    }

    /**
     * 保存检查
     *
     * @param menuAttributeSaveDto 菜单属性保存Dto
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private void saveCheck(MenuAttributeSaveDTO menuAttributeSaveDto) {

    }

    /**
     * 新增模型转换
     *
     * @param menuAttributeSaveDto 菜单属性保存Dto
     * @return MenuAttribute
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private MenuAttribute convertMenuAttributeSaveModel(MenuAttributeSaveDTO menuAttributeSaveDto) {
        return MenuAttributeConvert.INSTANCE.convertMenuAttribute(menuAttributeSaveDto);
    }

    /**
     * 修改菜单属性
     *
     * @param menuAttributeUpdateDto 菜单属性修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2023-08-29
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(MenuAttributeUpdateDTO menuAttributeUpdateDto) {
        updateCheck(menuAttributeUpdateDto);
        MenuAttribute menuAttribute = convertUpdateMenuAttributeModel(menuAttributeUpdateDto);
        LambdaUpdateWrapper<MenuAttribute> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(menuAttribute, lambdaUpdateWrapper);
        return menuAttributeRepository.update(menuAttribute, lambdaUpdateWrapper);
    }

    /**
     * 更新检查
     *
     * @param menuAttributeUpdateDto 菜单属性更新对象
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private void updateCheck(MenuAttributeUpdateDTO menuAttributeUpdateDto) {

    }

    /**
     * 构建修改条件
     *
     * @param menuAttribute 菜单属性
     * @param updateWrapper 更新Wrapper
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private void buildUpdateWrapper(MenuAttribute menuAttribute, LambdaUpdateWrapper<MenuAttribute> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(MenuAttribute::getId, menuAttribute.getId());
    }

    /**
     * 修改模型转换
     *
     * @param menuAttributeUpdateDto 菜单属性更新对象
     * @return MenuAttribute
     * @author zhouxinlei
     * @since 2023-08-29
     */
    public MenuAttribute convertUpdateMenuAttributeModel(MenuAttributeUpdateDTO menuAttributeUpdateDto) {
        ArgumentAssert.notNull(menuAttributeUpdateDto.getId(), "ID不能为空");
        return MenuAttributeConvert.INSTANCE.convertMenuAttribute(menuAttributeUpdateDto);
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
        return menuAttributeRepository.removeById(id);
    }
}
