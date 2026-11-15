package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.List;
import javax.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.principal.application.convert.UserRoleRelationConvert;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserRoleRelationDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserRoleRelationSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserRoleRelationUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserRoleRelationVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.UserRoleRelationService;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRoleRelationRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.UserRoleRelation;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 用户角色关联表 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-01-06 16:38:04
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserRoleRelationServiceImpl implements UserRoleRelationService {

    private final UserRoleRelationRepository userRoleRelationRepository;

    /**
     * 分页条件查询
     *
     * @param userRoleRelationDto 用户角色关联表DTO对象
     * @param page 分页入参
     * @return Page<UserRoleRelationVO>
     * @author zhouxinlei
     * @since 2026-01-06 16:38:04
     */
    @Override
    public Page<UserRoleRelationVO> page(Page<UserRoleRelation> page, UserRoleRelationDTO userRoleRelationDto) {
        queryPageCheck(userRoleRelationDto);
        UserRoleRelation userRoleRelation = convertPageQueryUserRoleRelation(userRoleRelationDto);
        QueryWrapper<UserRoleRelation> queryWrapper = new QueryWrapper<>(userRoleRelation);
        buildPageQueryWrapper(userRoleRelation, queryWrapper);
        Page<UserRoleRelation> userRoleRelationPage = userRoleRelationRepository.page(page, queryWrapper);
        return enhancePageResult(convertUserRoleRelationVoPage(userRoleRelationPage));
    }

    /**
     * 分页条件检查
     *
     * @param userRoleRelationDto 用户角色关联表DTO对象
     * @author zhouxinlei
     * @since 2026-01-06 16:38:04
     */
    private void queryPageCheck(UserRoleRelationDTO userRoleRelationDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param userRoleRelationDto 用户角色关联表DTO对象
     * @return UserRoleRelation
     * @author zhouxinlei
     * @since 2026-01-06 16:38:04
     */
    private UserRoleRelation convertPageQueryUserRoleRelation(UserRoleRelationDTO userRoleRelationDto) {
        return UserRoleRelationConvert.INSTANCE.convertUserRoleRelation(userRoleRelationDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param userRoleRelation 用户角色关联表
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2026-01-06 16:38:04
     */
    private void buildPageQueryWrapper(UserRoleRelation userRoleRelation, QueryWrapper<UserRoleRelation> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param userRoleRelationVoPage 分页显示VO
     * @return Page<UserRoleRelation>
     * @author zhouxinlei
     * @since 2026-01-06 16:38:04
     */
    private Page<UserRoleRelationVO> enhancePageResult(Page<UserRoleRelationVO> userRoleRelationVoPage) {
        userRoleRelationVoPage.getRecords().forEach(userRoleRelationVO -> {
        });
        return userRoleRelationVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<UserRoleRelation>
     * @author zhouxinlei
     * @since 2026-01-06 16:38:04
     */
    private Page<UserRoleRelationVO> convertUserRoleRelationVoPage(Page<UserRoleRelation> page) {
        return UserRoleRelationConvert.INSTANCE.convertUserRoleRelationVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param userRoleRelationDto 用户角色关联表DTO对象
     * @return List<UserRoleRelationVO>
     * @author zhouxinlei
     * @since 2026-01-06 16:38:04
     */
    @Override
    public List<UserRoleRelationVO> list(UserRoleRelationDTO userRoleRelationDto) {
        queryListCheck(userRoleRelationDto);
        UserRoleRelation userRoleRelation = convertUserRoleRelationListQuery(userRoleRelationDto);
        QueryWrapper<UserRoleRelation> queryWrapper = new QueryWrapper<>(userRoleRelation);
        buildListQueryWrapper(userRoleRelation, queryWrapper);
        List<UserRoleRelation> userRoleRelationList = userRoleRelationRepository.list(queryWrapper);
        List<UserRoleRelationVO> userRoleRelationVoList = convertUserRoleRelationVoList(userRoleRelationList);
        return enhanceListResult(userRoleRelationVoList);
    }

    /**
     * 集合条件检查
     *
     * @param userRoleRelationDto 用户角色关联表DTO对象
     * @author zhouxinlei
     * @since 2026-01-06 16:38:04
     */
    private void queryListCheck(UserRoleRelationDTO userRoleRelationDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param userRoleRelationDto 用户角色关联表DTO对象
     * @return Page<UserRoleRelation>
     * @author zhouxinlei
     * @since 2026-01-06 16:38:04
     */
    private UserRoleRelation convertUserRoleRelationListQuery(UserRoleRelationDTO userRoleRelationDto) {
        return UserRoleRelationConvert.INSTANCE.convertUserRoleRelation(userRoleRelationDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param userRoleRelation 用户角色关联表
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2026-01-06 16:38:04
     */
    private void buildListQueryWrapper(UserRoleRelation userRoleRelation, QueryWrapper<UserRoleRelation> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param userRoleRelationList 用户角色关联表列表
     * @return List<UserRoleRelationVO>
     * @author zhouxinlei
     * @since 2026-01-06 16:38:04
     */
    public List<UserRoleRelationVO> convertUserRoleRelationVoList(List<UserRoleRelation> userRoleRelationList) {
        return UserRoleRelationConvert.INSTANCE.convertUserRoleRelationVoList(userRoleRelationList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param userRoleRelationVoList 用户角色关联表VO列表
     * @return List<UserRoleRelation>
     * @author zhouxinlei
     * @since 2026-01-06 16:38:04
     */
    private List<UserRoleRelationVO> enhanceListResult(List<UserRoleRelationVO> userRoleRelationVoList) {
        userRoleRelationVoList.forEach(userRoleRelationVO -> {
        });
        return userRoleRelationVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return UserRoleRelationVO
     * @author zhouxinlei
     * @since 2026-01-06 16:38:04
     */
    @Override
    public UserRoleRelationVO getById(Long id) {
        UserRoleRelation userRoleRelation = userRoleRelationRepository.getById(id);
        UserRoleRelationVO userRoleRelationVo = convertUserRoleRelationVo(userRoleRelation);
        return enhanceResult(userRoleRelationVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param userRoleRelation 用户角色关联表
     * @return UserRoleRelationVO
     * @author zhouxinlei
     * @since 2026-01-06 16:38:04
     */
    private UserRoleRelationVO convertUserRoleRelationVo(UserRoleRelation userRoleRelation) {
        return UserRoleRelationConvert.INSTANCE.convertUserRoleRelationVo(userRoleRelation);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param userRoleRelationVO 用户角色关联表VO
     * @return UserRoleRelation
     * @author zhouxinlei
     * @since 2026-01-06 16:38:04
     */
    private UserRoleRelationVO enhanceResult(UserRoleRelationVO userRoleRelationVO) {
        return userRoleRelationVO;
    }

    /**
     * 新增用户角色关联表
     *
     * @param userRoleRelationSaveDto 用户角色关联表新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2026-01-06 16:38:04
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(UserRoleRelationSaveDTO userRoleRelationSaveDto) {
        saveCheck(userRoleRelationSaveDto);
        UserRoleRelation userRoleRelation = convertUserRoleRelationSaveModel(userRoleRelationSaveDto);
        return userRoleRelationRepository.save(userRoleRelation);
    }

    /**
     * 保存检查
     *
     * @param userRoleRelationSaveDto 用户角色关联表保存Dto
     * @author zhouxinlei
     * @since 2026-01-06 16:38:04
     */
    private void saveCheck(UserRoleRelationSaveDTO userRoleRelationSaveDto) {

    }

    /**
     * 新增模型转换
     *
     * @param userRoleRelationSaveDto 用户角色关联表保存Dto
     * @return UserRoleRelation
     * @author zhouxinlei
     * @since 2026-01-06 16:38:04
     */
    private UserRoleRelation convertUserRoleRelationSaveModel(UserRoleRelationSaveDTO userRoleRelationSaveDto) {
        return UserRoleRelationConvert.INSTANCE.convertUserRoleRelation(userRoleRelationSaveDto);
    }

    /**
     * 修改用户角色关联表
     *
     * @param userRoleRelationUpdateDto 用户角色关联表修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2026-01-06 16:38:04
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(UserRoleRelationUpdateDTO userRoleRelationUpdateDto) {
        updateCheck(userRoleRelationUpdateDto);
        UserRoleRelation userRoleRelation = convertUpdateUserRoleRelationModel(userRoleRelationUpdateDto);
        LambdaUpdateWrapper<UserRoleRelation> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(userRoleRelation, lambdaUpdateWrapper);
        return userRoleRelationRepository.update(userRoleRelation, lambdaUpdateWrapper);
    }

    /**
     * 更新检查
     *
     * @param userRoleRelationUpdateDto 用户角色关联表更新对象
     * @author zhouxinlei
     * @since 2026-01-06 16:38:04
     */
    private void updateCheck(UserRoleRelationUpdateDTO userRoleRelationUpdateDto) {

    }

    /**
     * 构建修改条件
     *
     * @param userRoleRelation 用户角色关联表
     * @param updateWrapper 更新Wrapper
     * @author zhouxinlei
     * @since 2026-01-06 16:38:04
     */
    private void buildUpdateWrapper(UserRoleRelation userRoleRelation, LambdaUpdateWrapper<UserRoleRelation> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(UserRoleRelation::getId, userRoleRelation.getId());
    }

    /**
     * 修改模型转换
     *
     * @param userRoleRelationUpdateDto 用户角色关联表更新对象
     * @return UserRoleRelation
     * @author zhouxinlei
     * @since 2026-01-06 16:38:04
     */
    public UserRoleRelation convertUpdateUserRoleRelationModel(UserRoleRelationUpdateDTO userRoleRelationUpdateDto) {
        ArgumentAssert.notNull(userRoleRelationUpdateDto.getId(), "ID不能为空");
        return UserRoleRelationConvert.INSTANCE.convertUserRoleRelation(userRoleRelationUpdateDto);
    }

    /**
     * 删除
     *
     * @param id id
     * @return boolean
     * @author zhouxinlei
     * @since 2026-01-06 16:38:04
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        return userRoleRelationRepository.removeById(id);
    }

    /**
     * Excel导入
     *
     * @param multipartFile 文件
     * @return Integer
     * @author zhouxinlei
     * @since 2026-01-06 16:38:04
     */
    @Override
    public Integer importExcel(MultipartFile multipartFile) {
        return 0;
    }

    /**
     * Excel导出
     *
     * @param userRoleRelationDto 用户角色关联表导出DTO
     * @param response            http response
     * @author zhouxinlei
     * @since 2026-01-06 16:38:04
     */
    @Override
    public void exportData(UserRoleRelationDTO userRoleRelationDto, HttpServletResponse response) {

    }
}
