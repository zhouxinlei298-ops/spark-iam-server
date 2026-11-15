package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import com.github.sparkzxl.oauth.administration.platform.application.convert.PlatformFlowExecutionConvert;
import com.github.sparkzxl.oauth.administration.platform.application.model.PlatformFlowExecutionDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.PlatformFlowExecutionSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.PlatformFlowExecutionUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.PlatformFlowExecutionVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.PlatformFlowExecutionService;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowExecutionRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowExecution;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 平台Flow执行步骤 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 16:29:50
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PlatformFlowExecutionServiceImpl implements PlatformFlowExecutionService {

    private final PlatformFlowExecutionRepository platformFlowExecutionRepository;

    /**
     * 分页条件查询
     *
     * @param platformFlowExecutionDto 平台Flow执行步骤DTO对象
     * @param page 分页入参
     * @return Page<PlatformFlowExecutionVO>
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    @Override
    public Page<PlatformFlowExecutionVO> page(Page<PlatformFlowExecution> page, PlatformFlowExecutionDTO platformFlowExecutionDto) {
        queryPageCheck(platformFlowExecutionDto);
        PlatformFlowExecution platformFlowExecution = convertPageQueryPlatformFlowExecution(platformFlowExecutionDto);
        QueryWrapper<PlatformFlowExecution> queryWrapper = new QueryWrapper<>(platformFlowExecution);
        buildPageQueryWrapper(platformFlowExecution, queryWrapper);
        Page<PlatformFlowExecution> platformFlowExecutionPage = platformFlowExecutionRepository.page(page, queryWrapper);
        return assignment(convertPlatformFlowExecutionVoPage(platformFlowExecutionPage));
    }

    /**
     * 分页条件检查
     *
     * @param platformFlowExecutionDto 平台Flow执行步骤DTO对象
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private void queryPageCheck(PlatformFlowExecutionDTO platformFlowExecutionDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param platformFlowExecutionDto 平台Flow执行步骤DTO对象
     * @return PlatformFlowExecution
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private PlatformFlowExecution convertPageQueryPlatformFlowExecution(PlatformFlowExecutionDTO platformFlowExecutionDto) {
        return PlatformFlowExecutionConvert.INSTANCE.convertPlatformFlowExecution(platformFlowExecutionDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param platformFlowExecution 平台Flow执行步骤
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private void buildPageQueryWrapper(PlatformFlowExecution platformFlowExecution, QueryWrapper<PlatformFlowExecution> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param platformFlowExecutionVoPage 分页显示VO
     * @return Page<PlatformFlowExecution>
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private Page<PlatformFlowExecutionVO> assignment(Page<PlatformFlowExecutionVO> platformFlowExecutionVoPage) {
        platformFlowExecutionVoPage.getRecords().forEach(platformFlowExecutionVo -> {
        });
        return platformFlowExecutionVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<PlatformFlowExecution>
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private Page<PlatformFlowExecutionVO> convertPlatformFlowExecutionVoPage(Page<PlatformFlowExecution> page) {
        return PlatformFlowExecutionConvert.INSTANCE.convertPlatformFlowExecutionVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param platformFlowExecutionDto 平台Flow执行步骤DTO对象
     * @return List<PlatformFlowExecutionVO>
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    @Override
    public List<PlatformFlowExecutionVO> list(PlatformFlowExecutionDTO platformFlowExecutionDto) {
        queryListCheck(platformFlowExecutionDto);
        PlatformFlowExecution platformFlowExecution = convertPlatformFlowExecutionListQuery(platformFlowExecutionDto);
        QueryWrapper<PlatformFlowExecution> queryWrapper = new QueryWrapper<>(platformFlowExecution);
        buildListQueryWrapper(platformFlowExecution, queryWrapper);
        List<PlatformFlowExecution> platformFlowExecutionList = platformFlowExecutionRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<PlatformFlowExecutionVO> platformFlowExecutionVoList = convertPlatformFlowExecutionVoList(platformFlowExecutionList);
        return assignment(platformFlowExecutionVoList);
    }

    /**
     * 集合条件检查
     *
     * @param platformFlowExecutionDto 平台Flow执行步骤DTO对象
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private void queryListCheck(PlatformFlowExecutionDTO platformFlowExecutionDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param platformFlowExecutionDto 平台Flow执行步骤DTO对象
     * @return Page<PlatformFlowExecution>
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private PlatformFlowExecution convertPlatformFlowExecutionListQuery(PlatformFlowExecutionDTO platformFlowExecutionDto) {
        return PlatformFlowExecutionConvert.INSTANCE.convertPlatformFlowExecution(platformFlowExecutionDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param platformFlowExecution 平台Flow执行步骤
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private void buildListQueryWrapper(PlatformFlowExecution platformFlowExecution, QueryWrapper<PlatformFlowExecution> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param platformFlowExecutionList 平台Flow执行步骤列表
     * @return List<PlatformFlowExecutionVO>
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    public List<PlatformFlowExecutionVO> convertPlatformFlowExecutionVoList(List<PlatformFlowExecution> platformFlowExecutionList) {
        return PlatformFlowExecutionConvert.INSTANCE.convertPlatformFlowExecutionVoList(platformFlowExecutionList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param platformFlowExecutionVoList 平台Flow执行步骤VO列表
     * @return List<PlatformFlowExecution>
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private List<PlatformFlowExecutionVO> assignment(List<PlatformFlowExecutionVO> platformFlowExecutionVoList) {
        platformFlowExecutionVoList.forEach(platformFlowExecutionVo -> {
        });
        return platformFlowExecutionVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return PlatformFlowExecutionVO
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    @Override
    public PlatformFlowExecutionVO getById(Long id) {
        PlatformFlowExecution platformFlowExecution = platformFlowExecutionRepository.getById(id);
        PlatformFlowExecutionVO platformFlowExecutionVo = convertPlatformFlowExecutionVo(platformFlowExecution);
        return assignment(platformFlowExecutionVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param platformFlowExecution 平台Flow执行步骤
     * @return PlatformFlowExecutionVO
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private PlatformFlowExecutionVO convertPlatformFlowExecutionVo(PlatformFlowExecution platformFlowExecution) {
        return PlatformFlowExecutionConvert.INSTANCE.convertPlatformFlowExecutionVo(platformFlowExecution);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param platformFlowExecutionVo 平台Flow执行步骤VO
     * @return PlatformFlowExecution
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private PlatformFlowExecutionVO assignment(PlatformFlowExecutionVO platformFlowExecutionVo) {
        return platformFlowExecutionVo;
    }

    /**
     * 新增平台Flow执行步骤
     *
     * @param platformFlowExecutionSaveDto 平台Flow执行步骤新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(PlatformFlowExecutionSaveDTO platformFlowExecutionSaveDto) {
        saveCheck(platformFlowExecutionSaveDto);
        PlatformFlowExecution platformFlowExecution = convertPlatformFlowExecutionSaveModel(platformFlowExecutionSaveDto);
        return platformFlowExecutionRepository.save(platformFlowExecution);
    }

    /**
     * 保存检查
     *
     * @param platformFlowExecutionSaveDto 平台Flow执行步骤保存Dto
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private void saveCheck(PlatformFlowExecutionSaveDTO platformFlowExecutionSaveDto) {

    }

    /**
     * 新增模型转换
     *
     * @param platformFlowExecutionSaveDto 平台Flow执行步骤保存Dto
     * @return PlatformFlowExecution
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private PlatformFlowExecution convertPlatformFlowExecutionSaveModel(PlatformFlowExecutionSaveDTO platformFlowExecutionSaveDto) {
        return PlatformFlowExecutionConvert.INSTANCE.convertPlatformFlowExecution(platformFlowExecutionSaveDto);
    }

    /**
     * 修改平台Flow执行步骤
     *
     * @param platformFlowExecutionUpdateDto 平台Flow执行步骤修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(PlatformFlowExecutionUpdateDTO platformFlowExecutionUpdateDto) {
        updateCheck(platformFlowExecutionUpdateDto);
        PlatformFlowExecution platformFlowExecution = convertUpdatePlatformFlowExecutionModel(platformFlowExecutionUpdateDto);
        LambdaUpdateWrapper<PlatformFlowExecution> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(platformFlowExecution, lambdaUpdateWrapper);
        return platformFlowExecutionRepository.update(platformFlowExecution, lambdaUpdateWrapper);
    }

    /**
     * 更新检查
     *
     * @param platformFlowExecutionUpdateDto 平台Flow执行步骤更新对象
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private void updateCheck(PlatformFlowExecutionUpdateDTO platformFlowExecutionUpdateDto) {

    }

    /**
     * 构建修改条件
     *
     * @param platformFlowExecution 平台Flow执行步骤
     * @param updateWrapper 更新Wrapper
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    private void buildUpdateWrapper(PlatformFlowExecution platformFlowExecution, LambdaUpdateWrapper<PlatformFlowExecution> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(PlatformFlowExecution::getId, platformFlowExecution.getId());
    }

    /**
     * 修改模型转换
     *
     * @param platformFlowExecutionUpdateDto 平台Flow执行步骤更新对象
     * @return PlatformFlowExecution
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    public PlatformFlowExecution convertUpdatePlatformFlowExecutionModel(PlatformFlowExecutionUpdateDTO platformFlowExecutionUpdateDto) {
        ArgumentAssert.notNull(platformFlowExecutionUpdateDto.getId(), "ID不能为空");
        return PlatformFlowExecutionConvert.INSTANCE.convertPlatformFlowExecution(platformFlowExecutionUpdateDto);
    }

    /**
     * 删除
     *
     * @param id id
     * @return boolean
     * @author zhouxinlei
     * @since 2026-08-02 16:29:50
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        return platformFlowExecutionRepository.removeById(id);
    }
}

