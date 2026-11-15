package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.List;
import javax.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.principal.application.convert.PasswordBlockConvert;
import com.github.sparkzxl.oauth.administration.principal.application.model.PasswordBlockDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PasswordBlockSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PasswordBlockUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PasswordBlockVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.PasswordBlockService;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.PasswordBlockRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.PasswordBlock;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 密码拦截 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-08-29
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PasswordBlockServiceImpl implements PasswordBlockService {

    private final PasswordBlockRepository passwordBlockRepository;

    /**
     * 分页条件查询
     *
     * @param passwordBlockDto 密码拦截DTO对象
     * @param page 分页入参
     * @return Page<PasswordBlockVO>
     * @author zhouxinlei
     * @since 2024-08-29
     */
    @Override
    public Page<PasswordBlockVO> page(Page<PasswordBlock> page, PasswordBlockDTO passwordBlockDto) {
        queryPageCheck(passwordBlockDto);
        PasswordBlock passwordBlock = convertPageQueryPasswordBlock(passwordBlockDto);
        QueryWrapper<PasswordBlock> queryWrapper = new QueryWrapper<>(passwordBlock);
        buildPageQueryWrapper(passwordBlock, queryWrapper);
        Page<PasswordBlock> passwordBlockPage = passwordBlockRepository.page(page, queryWrapper);
        return enhancePageResult(convertPasswordBlockVoPage(passwordBlockPage));
    }

    /**
     * 分页条件检查
     *
     * @param passwordBlockDto 密码拦截DTO对象
     * @author zhouxinlei
     * @since 2024-08-29
     */
    private void queryPageCheck(PasswordBlockDTO passwordBlockDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param passwordBlockDto 密码拦截DTO对象
     * @return PasswordBlock
     * @author zhouxinlei
     * @since 2024-08-29
     */
    private PasswordBlock convertPageQueryPasswordBlock(PasswordBlockDTO passwordBlockDto) {
        return PasswordBlockConvert.INSTANCE.convertPasswordBlock(passwordBlockDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param passwordBlock 密码拦截
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2024-08-29
     */
    private void buildPageQueryWrapper(PasswordBlock passwordBlock, QueryWrapper<PasswordBlock> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param passwordBlockVoPage 分页显示VO
     * @return Page<PasswordBlock>
     * @author zhouxinlei
     * @since 2024-08-29
     */
    private Page<PasswordBlockVO> enhancePageResult(Page<PasswordBlockVO> passwordBlockVoPage) {
        passwordBlockVoPage.getRecords().forEach(passwordBlockVO -> {
        });
        return passwordBlockVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<PasswordBlock>
     * @author zhouxinlei
     * @since 2024-08-29
     */
    private Page<PasswordBlockVO> convertPasswordBlockVoPage(Page<PasswordBlock> page) {
        return PasswordBlockConvert.INSTANCE.convertPasswordBlockVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param passwordBlockDto 密码拦截DTO对象
     * @return List<PasswordBlockVO>
     * @author zhouxinlei
     * @since 2024-08-29
     */
    @Override
    public List<PasswordBlockVO> list(PasswordBlockDTO passwordBlockDto) {
        queryListCheck(passwordBlockDto);
        PasswordBlock passwordBlock = convertPasswordBlockListQuery(passwordBlockDto);
        QueryWrapper<PasswordBlock> queryWrapper = new QueryWrapper<>(passwordBlock);
        buildListQueryWrapper(passwordBlock, queryWrapper);
        List<PasswordBlock> passwordBlockList = passwordBlockRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<PasswordBlockVO> passwordBlockVoList = convertPasswordBlockVoList(passwordBlockList);
        return enhanceListResult(passwordBlockVoList);
    }

    /**
     * 集合条件检查
     *
     * @param passwordBlockDto 密码拦截DTO对象
     * @author zhouxinlei
     * @since 2024-08-29
     */
    private void queryListCheck(PasswordBlockDTO passwordBlockDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param passwordBlockDto 密码拦截DTO对象
     * @return Page<PasswordBlock>
     * @author zhouxinlei
     * @since 2024-08-29
     */
    private PasswordBlock convertPasswordBlockListQuery(PasswordBlockDTO passwordBlockDto) {
        return PasswordBlockConvert.INSTANCE.convertPasswordBlock(passwordBlockDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param passwordBlock 密码拦截
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2024-08-29
     */
    private void buildListQueryWrapper(PasswordBlock passwordBlock, QueryWrapper<PasswordBlock> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param passwordBlockList 密码拦截列表
     * @return List<PasswordBlockVO>
     * @author zhouxinlei
     * @since 2024-08-29
     */
    public List<PasswordBlockVO> convertPasswordBlockVoList(List<PasswordBlock> passwordBlockList) {
        return PasswordBlockConvert.INSTANCE.convertPasswordBlockVoList(passwordBlockList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param passwordBlockVoList 密码拦截VO列表
     * @return List<PasswordBlock>
     * @author zhouxinlei
     * @since 2024-08-29
     */
    private List<PasswordBlockVO> enhanceListResult(List<PasswordBlockVO> passwordBlockVoList) {
        passwordBlockVoList.forEach(passwordBlockVO -> {
        });
        return passwordBlockVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return PasswordBlockVO
     * @author zhouxinlei
     * @since 2024-08-29
     */
    @Override
    public PasswordBlockVO getById(Long id) {
        PasswordBlock passwordBlock = passwordBlockRepository.getById(id);
        PasswordBlockVO passwordBlockVo = convertPasswordBlockVo(passwordBlock);
        return enhanceResult(passwordBlockVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param passwordBlock 密码拦截
     * @return PasswordBlockVO
     * @author zhouxinlei
     * @since 2024-08-29
     */
    private PasswordBlockVO convertPasswordBlockVo(PasswordBlock passwordBlock) {
        return PasswordBlockConvert.INSTANCE.convertPasswordBlockVo(passwordBlock);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param passwordBlockVO 密码拦截VO
     * @return PasswordBlock
     * @author zhouxinlei
     * @since 2024-08-29
     */
    private PasswordBlockVO enhanceResult(PasswordBlockVO passwordBlockVO) {
        return passwordBlockVO;
    }

    /**
     * 新增密码拦截
     *
     * @param passwordBlockSaveDto 密码拦截新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2024-08-29
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(PasswordBlockSaveDTO passwordBlockSaveDto) {
        saveCheck(passwordBlockSaveDto);
        PasswordBlock passwordBlock = convertPasswordBlockSaveModel(passwordBlockSaveDto);
        return passwordBlockRepository.save(passwordBlock);
    }

    /**
     * 保存检查
     *
     * @param passwordBlockSaveDto 密码拦截保存Dto
     * @author zhouxinlei
     * @since 2024-08-29
     */
    private void saveCheck(PasswordBlockSaveDTO passwordBlockSaveDto) {

    }

    /**
     * 新增模型转换
     *
     * @param passwordBlockSaveDto 密码拦截保存Dto
     * @return PasswordBlock
     * @author zhouxinlei
     * @since 2024-08-29
     */
    private PasswordBlock convertPasswordBlockSaveModel(PasswordBlockSaveDTO passwordBlockSaveDto) {
        return PasswordBlockConvert.INSTANCE.convertPasswordBlock(passwordBlockSaveDto);
    }

    /**
     * 修改密码拦截
     *
     * @param passwordBlockUpdateDto 密码拦截修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2024-08-29
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(PasswordBlockUpdateDTO passwordBlockUpdateDto) {
        updateCheck(passwordBlockUpdateDto);
        PasswordBlock passwordBlock = convertUpdatePasswordBlockModel(passwordBlockUpdateDto);
        LambdaUpdateWrapper<PasswordBlock> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(passwordBlock, lambdaUpdateWrapper);
        return passwordBlockRepository.update(passwordBlock, lambdaUpdateWrapper);
    }

    /**
     * 更新检查
     *
     * @param passwordBlockUpdateDto 密码拦截更新对象
     * @author zhouxinlei
     * @since 2024-08-29
     */
    private void updateCheck(PasswordBlockUpdateDTO passwordBlockUpdateDto) {

    }

    /**
     * 构建修改条件
     *
     * @param passwordBlock 密码拦截
     * @param updateWrapper 更新Wrapper
     * @author zhouxinlei
     * @since 2024-08-29
     */
    private void buildUpdateWrapper(PasswordBlock passwordBlock, LambdaUpdateWrapper<PasswordBlock> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(PasswordBlock::getId, passwordBlock.getId());
    }

    /**
     * 修改模型转换
     *
     * @param passwordBlockUpdateDto 密码拦截更新对象
     * @return PasswordBlock
     * @author zhouxinlei
     * @since 2024-08-29
     */
    public PasswordBlock convertUpdatePasswordBlockModel(PasswordBlockUpdateDTO passwordBlockUpdateDto) {
        ArgumentAssert.notNull(passwordBlockUpdateDto.getId(), "ID不能为空");
        return PasswordBlockConvert.INSTANCE.convertPasswordBlock(passwordBlockUpdateDto);
    }

    /**
     * 删除
     *
     * @param id id
     * @return boolean
     * @author zhouxinlei
     * @since 2024-08-29
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        return passwordBlockRepository.removeById(id);
    }

    /**
     * Excel导入
     *
     * @param multipartFile 文件
     * @return Integer
     * @author zhouxinlei
     * @since 2024-08-29
     */
    @Override
    public Integer importExcel(MultipartFile multipartFile) {
        return 0;
    }

    /**
     * Excel导出
     *
     * @param passwordBlockDto 密码拦截导出DTO
     * @param response         http response
     * @author zhouxinlei
     * @since 2024-08-29
     */
    @Override
    public void exportData(PasswordBlockDTO passwordBlockDto, HttpServletResponse response) {

    }
}
