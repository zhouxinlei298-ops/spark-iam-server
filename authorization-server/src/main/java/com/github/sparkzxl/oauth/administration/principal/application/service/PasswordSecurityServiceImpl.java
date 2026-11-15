package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.List;
import javax.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.principal.application.convert.PasswordSecurityConvert;
import com.github.sparkzxl.oauth.administration.principal.application.model.PasswordSecurityDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PasswordSecuritySaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PasswordSecurityUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PasswordSecurityVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.PasswordSecurityService;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.PasswordSecurityRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.PasswordSecurity;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 密码安全配置 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-04-26
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PasswordSecurityServiceImpl implements PasswordSecurityService {

    private final PasswordSecurityRepository passwordSecurityRepository;

    /**
     * 分页条件查询
     *
     * @param passwordSecurityDto 密码安全配置DTO对象
     * @param page 分页入参
     * @return Page<PasswordSecurityVO>
     * @author zhouxinlei
     * @since 2024-04-26
     */
    @Override
    public Page<PasswordSecurityVO> page(Page<PasswordSecurity> page, PasswordSecurityDTO passwordSecurityDto) {
        queryPageCheck(passwordSecurityDto);
        PasswordSecurity passwordSecurity = convertPageQueryPasswordSecurity(passwordSecurityDto);
        QueryWrapper<PasswordSecurity> queryWrapper = new QueryWrapper<>(passwordSecurity);
        buildPageQueryWrapper(passwordSecurity, queryWrapper);
        Page<PasswordSecurity> passwordSecurityPage = passwordSecurityRepository.page(page, queryWrapper);
        return enhancePageResult(convertPasswordSecurityVoPage(passwordSecurityPage));
    }

    /**
     * 分页条件检查
     *
     * @param passwordSecurityDto 密码安全配置DTO对象
     * @author zhouxinlei
     * @since 2024-04-26
     */
    private void queryPageCheck(PasswordSecurityDTO passwordSecurityDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param passwordSecurityDto 密码安全配置DTO对象
     * @return PasswordSecurity
     * @author zhouxinlei
     * @since 2024-04-26
     */
    private PasswordSecurity convertPageQueryPasswordSecurity(PasswordSecurityDTO passwordSecurityDto) {
        return PasswordSecurityConvert.INSTANCE.convertPasswordSecurity(passwordSecurityDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param passwordSecurity 密码安全配置
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2024-04-26
     */
    private void buildPageQueryWrapper(PasswordSecurity passwordSecurity, QueryWrapper<PasswordSecurity> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param passwordSecurityVoPage 分页显示VO
     * @return Page<PasswordSecurity>
     * @author zhouxinlei
     * @since 2024-04-26
     */
    private Page<PasswordSecurityVO> enhancePageResult(Page<PasswordSecurityVO> passwordSecurityVoPage) {
        passwordSecurityVoPage.getRecords().forEach(passwordSecurityVO -> {
        });
        return passwordSecurityVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<PasswordSecurity>
     * @author zhouxinlei
     * @since 2024-04-26
     */
    private Page<PasswordSecurityVO> convertPasswordSecurityVoPage(Page<PasswordSecurity> page) {
        return PasswordSecurityConvert.INSTANCE.convertPasswordSecurityVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param passwordSecurityDto 密码安全配置DTO对象
     * @return List<PasswordSecurityVO>
     * @author zhouxinlei
     * @since 2024-04-26
     */
    @Override
    public List<PasswordSecurityVO> list(PasswordSecurityDTO passwordSecurityDto) {
        queryListCheck(passwordSecurityDto);
        PasswordSecurity passwordSecurity = convertPasswordSecurityListQuery(passwordSecurityDto);
        QueryWrapper<PasswordSecurity> queryWrapper = new QueryWrapper<>(passwordSecurity);
        buildListQueryWrapper(passwordSecurity, queryWrapper);
        List<PasswordSecurity> passwordSecurityList = passwordSecurityRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<PasswordSecurityVO> passwordSecurityVoList = convertPasswordSecurityVoList(passwordSecurityList);
        return enhanceListResult(passwordSecurityVoList);
    }

    /**
     * 集合条件检查
     *
     * @param passwordSecurityDto 密码安全配置DTO对象
     * @author zhouxinlei
     * @since 2024-04-26
     */
    private void queryListCheck(PasswordSecurityDTO passwordSecurityDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param passwordSecurityDto 密码安全配置DTO对象
     * @return Page<PasswordSecurity>
     * @author zhouxinlei
     * @since 2024-04-26
     */
    private PasswordSecurity convertPasswordSecurityListQuery(PasswordSecurityDTO passwordSecurityDto) {
        return PasswordSecurityConvert.INSTANCE.convertPasswordSecurity(passwordSecurityDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param passwordSecurity 密码安全配置
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2024-04-26
     */
    private void buildListQueryWrapper(PasswordSecurity passwordSecurity, QueryWrapper<PasswordSecurity> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param passwordSecurityList 密码安全配置列表
     * @return List<PasswordSecurityVO>
     * @author zhouxinlei
     * @since 2024-04-26
     */
    public List<PasswordSecurityVO> convertPasswordSecurityVoList(List<PasswordSecurity> passwordSecurityList) {
        return PasswordSecurityConvert.INSTANCE.convertPasswordSecurityVoList(passwordSecurityList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param passwordSecurityVoList 密码安全配置VO列表
     * @return List<PasswordSecurity>
     * @author zhouxinlei
     * @since 2024-04-26
     */
    private List<PasswordSecurityVO> enhanceListResult(List<PasswordSecurityVO> passwordSecurityVoList) {
        passwordSecurityVoList.forEach(passwordSecurityVO -> {
        });
        return passwordSecurityVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return PasswordSecurityVO
     * @author zhouxinlei
     * @since 2024-04-26
     */
    @Override
    public PasswordSecurityVO getById(Long id) {
        PasswordSecurity passwordSecurity = passwordSecurityRepository.getById(id);
        PasswordSecurityVO passwordSecurityVo = convertPasswordSecurityVo(passwordSecurity);
        return enhanceResult(passwordSecurityVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param passwordSecurity 密码安全配置
     * @return PasswordSecurityVO
     * @author zhouxinlei
     * @since 2024-04-26
     */
    private PasswordSecurityVO convertPasswordSecurityVo(PasswordSecurity passwordSecurity) {
        return PasswordSecurityConvert.INSTANCE.convertPasswordSecurityVo(passwordSecurity);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param passwordSecurityVO 密码安全配置VO
     * @return PasswordSecurity
     * @author zhouxinlei
     * @since 2024-04-26
     */
    private PasswordSecurityVO enhanceResult(PasswordSecurityVO passwordSecurityVO) {
        return passwordSecurityVO;
    }

    /**
     * 新增密码安全配置
     *
     * @param passwordSecuritySaveDto 密码安全配置新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2024-04-26
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(PasswordSecuritySaveDTO passwordSecuritySaveDto) {
        saveCheck(passwordSecuritySaveDto);
        PasswordSecurity passwordSecurity = convertPasswordSecuritySaveModel(passwordSecuritySaveDto);
        return passwordSecurityRepository.save(passwordSecurity);
    }

    /**
     * 保存检查
     *
     * @param passwordSecuritySaveDto 密码安全配置保存Dto
     * @author zhouxinlei
     * @since 2024-04-26
     */
    private void saveCheck(PasswordSecuritySaveDTO passwordSecuritySaveDto) {

    }

    /**
     * 新增模型转换
     *
     * @param passwordSecuritySaveDto 密码安全配置保存Dto
     * @return PasswordSecurity
     * @author zhouxinlei
     * @since 2024-04-26
     */
    private PasswordSecurity convertPasswordSecuritySaveModel(PasswordSecuritySaveDTO passwordSecuritySaveDto) {
        return PasswordSecurityConvert.INSTANCE.convertPasswordSecurity(passwordSecuritySaveDto);
    }

    /**
     * 修改密码安全配置
     *
     * @param passwordSecurityUpdateDto 密码安全配置修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2024-04-26
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(PasswordSecurityUpdateDTO passwordSecurityUpdateDto) {
        updateCheck(passwordSecurityUpdateDto);
        PasswordSecurity passwordSecurity = convertUpdatePasswordSecurityModel(passwordSecurityUpdateDto);
        LambdaUpdateWrapper<PasswordSecurity> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(passwordSecurity, lambdaUpdateWrapper);
        return passwordSecurityRepository.update(passwordSecurity, lambdaUpdateWrapper);
    }

    /**
     * 更新检查
     *
     * @param passwordSecurityUpdateDto 密码安全配置更新对象
     * @author zhouxinlei
     * @since 2024-04-26
     */
    private void updateCheck(PasswordSecurityUpdateDTO passwordSecurityUpdateDto) {

    }

    /**
     * 构建修改条件
     *
     * @param passwordSecurity 密码安全配置
     * @param updateWrapper 更新Wrapper
     * @author zhouxinlei
     * @since 2024-04-26
     */
    private void buildUpdateWrapper(PasswordSecurity passwordSecurity, LambdaUpdateWrapper<PasswordSecurity> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(PasswordSecurity::getId, passwordSecurity.getId());
    }

    /**
     * 修改模型转换
     *
     * @param passwordSecurityUpdateDto 密码安全配置更新对象
     * @return PasswordSecurity
     * @author zhouxinlei
     * @since 2024-04-26
     */
    public PasswordSecurity convertUpdatePasswordSecurityModel(PasswordSecurityUpdateDTO passwordSecurityUpdateDto) {
        ArgumentAssert.notNull(passwordSecurityUpdateDto.getId(), "ID不能为空");
        return PasswordSecurityConvert.INSTANCE.convertPasswordSecurity(passwordSecurityUpdateDto);
    }

    /**
     * 删除
     *
     * @param id id
     * @return boolean
     * @author zhouxinlei
     * @since 2024-04-26
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        return passwordSecurityRepository.removeById(id);
    }

    /**
     * Excel导入
     *
     * @param multipartFile 文件
     * @return Integer
     * @author zhouxinlei
     * @since 2024-04-26
     */
    @Override
    public Integer importExcel(MultipartFile multipartFile) {
        return 0;
    }

    /**
     * Excel导出
     *
     * @param passwordSecurityDto 密码安全配置导出DTO
     * @param response            http response
     * @author zhouxinlei
     * @since 2024-04-26
     */
    @Override
    public void exportData(PasswordSecurityDTO passwordSecurityDto, HttpServletResponse response) {

    }
}
