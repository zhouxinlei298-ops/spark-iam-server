package org.apollo.oauth.administration.organization.application.service;

import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.Collection;
import java.util.List;
import javax.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.organization.application.convert.EnterpriseSubjectConvert;
import org.apollo.oauth.administration.organization.application.model.EnterpriseSubjectDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseSubjectSaveDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseSubjectUpdateDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseSubjectVO;
import org.apollo.oauth.administration.organization.application.service.EnterpriseSubjectService;
import org.apollo.oauth.administration.organization.domain.repository.EnterpriseRepository;
import org.apollo.oauth.administration.organization.domain.repository.EnterpriseSubjectRepository;
import org.apollo.oauth.administration.organization.infrastructure.entity.Enterprise;
import org.apollo.oauth.administration.organization.infrastructure.entity.EnterpriseSubject;
import org.apollo.oauth.administration.protection.domain.model.ProtectedFieldCode;
import org.apollo.oauth.administration.protection.domain.model.ProtectionOwnerType;
import org.apollo.oauth.administration.shared.application.port.CurrentTenantProvider;
import org.apollo.protection.sdk.spring.ProtectedOperation;
import org.apollo.protection.sdk.spring.ProtectedQueryCriteriaApplier;
import org.apollo.protection.sdk.spring.ProtectedQueryCriteriaHolder;
import org.apollo.oauth.protection.operation.ProtectionWritePlan;
import org.apollo.oauth.protection.operation.UserCenterProtectionOperations;
import org.apollo.oauth.protection.operation.UserCenterWriteOutcome;
import org.apollo.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 企业基本户信息 服务实现类
 * </p>
 *
 * @author lxy
 * @since 2024-09-03
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EnterpriseSubjectServiceImpl implements EnterpriseSubjectService {

    private final EnterpriseSubjectRepository enterpriseSubjectRepository;
    private final EnterpriseRepository enterpriseRepository;
    private final UserCenterProtectionOperations userCenterProtectionOperations;
    private final ProtectedQueryCriteriaApplier<QueryWrapper<?>> protectedQueryCriteriaApplier;
    private final CurrentTenantProvider currentTenantProvider;

    /**
     * 分页条件查询
     *
     * @param enterpriseSubjectDto: 企业基本户信息DTO对象
     * @param page:                 分页入参
     * @return Page<EnterpriseSubjectVO>
     * @author lxy
     * @since 2024-09-03
     */
    @Override
    @ProtectedOperation(ownerType = ProtectionOwnerType.Code.ENTERPRISE_SUBJECT, query = true)
    public Page<EnterpriseSubjectVO> page(Page<EnterpriseSubject> page, EnterpriseSubjectDTO enterpriseSubjectDto) {
        queryPageCheck(enterpriseSubjectDto);
        EnterpriseSubject enterpriseSubject = clearProtectedQueryColumns(convertPageQueryEnterpriseSubject(enterpriseSubjectDto));
        QueryWrapper<EnterpriseSubject> queryWrapper = new QueryWrapper<>(enterpriseSubject);
        buildPageQueryWrapper(enterpriseSubject, queryWrapper);
        applyProtectedQueryCriteria(queryWrapper);
        Page<EnterpriseSubject> enterpriseSubjectPage = enterpriseSubjectRepository.page(page, queryWrapper);
        return enhancePageResult(convertEnterpriseSubjectVoPage(enterpriseSubjectPage));
    }

    /**
     * 分页条件检查
     *
     * @param enterpriseSubjectDto: 企业基本户信息DTO对象
     * @author lxy
     * @since 2024-09-03
     */
    private void queryPageCheck(EnterpriseSubjectDTO enterpriseSubjectDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param enterpriseSubjectDto: 企业基本户信息DTO对象
     * @return EnterpriseSubject
     * @author lxy
     * @since 2024-09-03
     */
    private EnterpriseSubject convertPageQueryEnterpriseSubject(EnterpriseSubjectDTO enterpriseSubjectDto) {
        return EnterpriseSubjectConvert.INSTANCE.convertEnterpriseSubject(enterpriseSubjectDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param enterpriseSubject: 企业基本户信息
     * @param queryWrapper:      查询Wrapper
     * @author lxy
     * @since 2024-09-03
     */
    private void buildPageQueryWrapper(EnterpriseSubject enterpriseSubject, QueryWrapper<EnterpriseSubject> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param enterpriseSubjectVoPage: 分页显示VO
     * @return Page<EnterpriseSubject>
     * @author lxy
     * @since 2024-09-03
     */
    private Page<EnterpriseSubjectVO> enhancePageResult(Page<EnterpriseSubjectVO> enterpriseSubjectVoPage) {
        enterpriseSubjectVoPage.getRecords().forEach(enterpriseSubjectVO -> {
        });
        return enterpriseSubjectVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page: 分页显示VO
     * @return Page<EnterpriseSubject>
     * @author lxy
     * @since 2024-09-03
     */
    private Page<EnterpriseSubjectVO> convertEnterpriseSubjectVoPage(Page<EnterpriseSubject> page) {
        return EnterpriseSubjectConvert.INSTANCE.convertEnterpriseSubjectVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param enterpriseSubjectDto: 企业基本户信息DTO对象
     * @return List<EnterpriseSubjectVO>
     * @author lxy
     * @since 2024-09-03
     */
    @Override
    @ProtectedOperation(ownerType = ProtectionOwnerType.Code.ENTERPRISE_SUBJECT, query = true)
    public List<EnterpriseSubjectVO> list(EnterpriseSubjectDTO enterpriseSubjectDto) {
        queryListCheck(enterpriseSubjectDto);
        EnterpriseSubject enterpriseSubject = clearProtectedQueryColumns(convertEnterpriseSubjectListQuery(enterpriseSubjectDto));
        QueryWrapper<EnterpriseSubject> queryWrapper = new QueryWrapper<>(enterpriseSubject);
        buildListQueryWrapper(enterpriseSubject, queryWrapper);
        applyProtectedQueryCriteria(queryWrapper);
        List<EnterpriseSubject> enterpriseSubjectList = enterpriseSubjectRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<EnterpriseSubjectVO> enterpriseSubjectVoList = convertEnterpriseSubjectVoList(enterpriseSubjectList);
        return enhanceListResult(enterpriseSubjectVoList);
    }

    /**
     * 集合条件检查
     *
     * @param enterpriseSubjectDto: 企业基本户信息DTO对象
     * @author lxy
     * @since 2024-09-03
     */
    private void queryListCheck(EnterpriseSubjectDTO enterpriseSubjectDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param enterpriseSubjectDto: 企业基本户信息DTO对象
     * @return Page<EnterpriseSubject>
     * @author lxy
     * @since 2024-09-03
     */
    private EnterpriseSubject convertEnterpriseSubjectListQuery(EnterpriseSubjectDTO enterpriseSubjectDto) {
        return EnterpriseSubjectConvert.INSTANCE.convertEnterpriseSubject(enterpriseSubjectDto);
    }

    private EnterpriseSubject clearProtectedQueryColumns(EnterpriseSubject enterpriseSubject) {
        if (enterpriseSubject != null) {
            enterpriseSubject.setOpenBankAccount(null);
        }
        return enterpriseSubject;
    }

    private void applyProtectedQueryCriteria(QueryWrapper<EnterpriseSubject> queryWrapper) {
        protectedQueryCriteriaApplier.apply(ProtectionOwnerType.ENTERPRISE_SUBJECT.getCode(), queryWrapper,
                ProtectedQueryCriteriaHolder.get());
    }

    /**
     * 构建列表查询条件
     *
     * @param enterpriseSubject: 企业基本户信息
     * @param queryWrapper:      查询Wrapper
     * @author lxy
     * @since 2024-09-03
     */
    private void buildListQueryWrapper(EnterpriseSubject enterpriseSubject, QueryWrapper<EnterpriseSubject> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param enterpriseSubjectList: 企业基本户信息列表
     * @return List<EnterpriseSubjectVO>
     * @author lxy
     * @since 2024-09-03
     */
    public List<EnterpriseSubjectVO> convertEnterpriseSubjectVoList(List<EnterpriseSubject> enterpriseSubjectList) {
        return EnterpriseSubjectConvert.INSTANCE.convertEnterpriseSubjectVoList(enterpriseSubjectList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param enterpriseSubjectVoList: 企业基本户信息VO列表
     * @return List<EnterpriseSubject>
     * @author lxy
     * @since 2024-09-03
     */
    private List<EnterpriseSubjectVO> enhanceListResult(List<EnterpriseSubjectVO> enterpriseSubjectVoList) {
        enterpriseSubjectVoList.forEach(enterpriseSubjectVO -> {
        });
        return enterpriseSubjectVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id: id
     * @return EnterpriseSubjectVO
     * @author lxy
     * @since 2024-09-03
     */
    @Override
    @ProtectedOperation(ownerType = ProtectionOwnerType.Code.ENTERPRISE_SUBJECT)
    public EnterpriseSubjectVO getById(Long id) {
        EnterpriseSubject enterpriseSubject = enterpriseSubjectRepository.getById(id);
        EnterpriseSubjectVO enterpriseSubjectVo = convertEnterpriseSubjectVo(enterpriseSubject);
        return enhanceResult(enterpriseSubjectVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param enterpriseSubject: 企业基本户信息
     * @return EnterpriseSubjectVO
     * @author lxy
     * @since 2024-09-03
     */
    private EnterpriseSubjectVO convertEnterpriseSubjectVo(EnterpriseSubject enterpriseSubject) {
        return EnterpriseSubjectConvert.INSTANCE.convertEnterpriseSubjectVo(enterpriseSubject);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param enterpriseSubjectVO: 企业基本户信息VO
     * @return EnterpriseSubject
     * @author lxy
     * @since 2024-09-03
     */
    private EnterpriseSubjectVO enhanceResult(EnterpriseSubjectVO enterpriseSubjectVO) {
        return enterpriseSubjectVO;
    }

    /**
     * 新增企业基本户信息
     *
     * @param enterpriseSubjectSaveDto 企业基本户信息新增对象
     * @return boolean
     * @author lxy
     * @since 2024-09-03
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(EnterpriseSubjectSaveDTO enterpriseSubjectSaveDto) {
        saveCheck(enterpriseSubjectSaveDto);
        EnterpriseSubject enterpriseSubject = convertEnterpriseSubjectSaveModel(enterpriseSubjectSaveDto);
        enterpriseSubject.setId(enterpriseSubject.getId() == null ? IdUtil.getSnowflakeNextId() : enterpriseSubject.getId());
        String tenantId = currentTenantProvider.currentTenantId();
        ArgumentAssert.notEmpty(tenantId, "租户不能为空");
        enterpriseSubject.setTenantId(tenantId);
        if (StringUtils.isNotEmpty(enterpriseSubject.getSocialCreditCode()) && StringUtils.isEmpty(enterpriseSubject.getEnterpriseName())) {
            Enterprise enterprise = enterpriseRepository.getBySocialCreditCode(enterpriseSubject.getSocialCreditCode());
            ArgumentAssert.notNull(enterprise, "企业不存在");
            enterpriseSubject.setEnterpriseName(enterprise.getEnterpriseName());
        }
        UserCenterWriteOutcome<Boolean> outcome = userCenterProtectionOperations.save(
                enterpriseSubject, tenantId, enterpriseSubject.getId(), command -> {
                    if (!enterpriseSubjectRepository.save(enterpriseSubject)) {
                        throw new IllegalStateException("企业基本户信息保存失败");
                    }
                    return Boolean.TRUE;
                });
        return Boolean.TRUE.equals(outcome.getValue());
    }

    /**
     * 保存检查
     *
     * @param enterpriseSubjectSaveDto: 企业基本户信息保存Dto
     * @author lxy
     * @since 2024-09-03
     */
    private void saveCheck(EnterpriseSubjectSaveDTO enterpriseSubjectSaveDto) {

    }

    /**
     * 新增模型转换
     *
     * @param enterpriseSubjectSaveDto: 企业基本户信息保存Dto
     * @return EnterpriseSubject
     * @author lxy
     * @since 2024-09-03
     */
    private EnterpriseSubject convertEnterpriseSubjectSaveModel(EnterpriseSubjectSaveDTO enterpriseSubjectSaveDto) {
        return EnterpriseSubjectConvert.INSTANCE.convertEnterpriseSubject(enterpriseSubjectSaveDto);
    }

    /**
     * 修改企业基本户信息
     *
     * @param enterpriseSubjectUpdateDto 企业基本户信息修改Dto
     * @return boolean
     * @author lxy
     * @since 2024-09-03
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(EnterpriseSubjectUpdateDTO enterpriseSubjectUpdateDto) {
        updateCheck(enterpriseSubjectUpdateDto);
        EnterpriseSubject enterpriseSubject = convertUpdateEnterpriseSubjectModel(enterpriseSubjectUpdateDto);
        EnterpriseSubject current = enterpriseSubjectRepository.getById(enterpriseSubject.getId());
        ArgumentAssert.notNull(current, "企业基本户信息不存在");
        enterpriseSubject.setTenantId(current.getTenantId());
        UserCenterWriteOutcome<Boolean> outcome = userCenterProtectionOperations.update(
                enterpriseSubject, current.getTenantId(), enterpriseSubject.getId(), enterpriseSubjectUpdateDto.getProtectedClearFieldCodes(),
                command -> {
                    if (!updateEnterpriseSubject(enterpriseSubject, command.getWritePlan())) {
                        throw new IllegalStateException("企业基本户信息更新失败");
                    }
                    return Boolean.TRUE;
                });
        return Boolean.TRUE.equals(outcome.getValue());
    }

    /**
     * 更新检查
     *
     * @param enterpriseSubjectUpdateDto: 企业基本户信息更新对象
     * @author lxy
     * @since 2024-09-03
     */
    private void updateCheck(EnterpriseSubjectUpdateDTO enterpriseSubjectUpdateDto) {

    }

    /**
     * 构建修改条件
     *
     * @param enterpriseSubject: 企业基本户信息
     * @param updateWrapper:     更新Wrapper
     * @author lxy
     * @since 2024-09-03
     */
    private void buildUpdateWrapper(EnterpriseSubject enterpriseSubject, LambdaUpdateWrapper<EnterpriseSubject> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(EnterpriseSubject::getId, enterpriseSubject.getId());
    }

    private boolean updateEnterpriseSubject(EnterpriseSubject enterpriseSubject, ProtectionWritePlan plan) {
        if (!plan.shouldWrite(ProtectedFieldCode.ENTERPRISE_SUBJECT_OPEN_BANK_ACCOUNT)) {
            enterpriseSubject.setOpenBankAccount(null);
        }
        LambdaUpdateWrapper<EnterpriseSubject> updateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(enterpriseSubject, updateWrapper);
        if (!enterpriseSubjectRepository.update(enterpriseSubject, updateWrapper)) {
            return false;
        }
        if (!plan.shouldClear(ProtectedFieldCode.ENTERPRISE_SUBJECT_OPEN_BANK_ACCOUNT)) {
            return true;
        }
        LambdaUpdateWrapper<EnterpriseSubject> clearWrapper = new LambdaUpdateWrapper<>();
        clearWrapper.eq(EnterpriseSubject::getId, enterpriseSubject.getId());
        clearWrapper.set(EnterpriseSubject::getOpenBankAccount, null);
        return enterpriseSubjectRepository.update(null, clearWrapper);
    }

    /**
     * 修改模型转换
     *
     * @param enterpriseSubjectUpdateDto: 企业基本户信息更新对象
     * @return EnterpriseSubject
     * @author lxy
     * @since 2024-09-03
     */
    public EnterpriseSubject convertUpdateEnterpriseSubjectModel(EnterpriseSubjectUpdateDTO enterpriseSubjectUpdateDto) {
        ArgumentAssert.notNull(enterpriseSubjectUpdateDto.getId(), "ID不能为空");
        return EnterpriseSubjectConvert.INSTANCE.convertEnterpriseSubject(enterpriseSubjectUpdateDto);
    }

    /**
     * 删除
     *
     * @param id: id
     * @return boolean
     * @author lxy
     * @since 2024-09-03
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        EnterpriseSubject enterpriseSubject = enterpriseSubjectRepository.getById(id);
        if (enterpriseSubject == null) {
            return false;
        }
        return userCenterProtectionOperations.delete(enterpriseSubject.getTenantId(),
                ProtectionOwnerType.ENTERPRISE_SUBJECT.getCode(), id,
                command -> enterpriseSubjectRepository.removeById(command.getOwnerId()));
    }

    /**
     * Excel导入
     *
     * @param multipartFile: 文件
     * @return Integer
     * @author lxy
     * @since 2024-09-03
     */
    @Override
    public Integer importExcel(MultipartFile multipartFile) {
        return 0;
    }

    /**
     * Excel导出
     *
     * @param enterpriseSubjectDto 企业基本户信息导出DTO
     * @param response             http response
     * @author lxy
     * @since 2024-09-03
     */
    @Override
    public void exportData(EnterpriseSubjectDTO enterpriseSubjectDto, HttpServletResponse response) {

    }

    /**
     * {@inheritDoc}
     */
    @Override
    @ProtectedOperation(ownerType = ProtectionOwnerType.Code.ENTERPRISE_SUBJECT)
    public EnterpriseSubjectVO getByCode(String code) {
        EnterpriseSubject enterpriseSubject = enterpriseSubjectRepository.getOne(new LambdaQueryWrapper<EnterpriseSubject>()
                .eq(EnterpriseSubject::getSocialCreditCode, code));
        if (enterpriseSubject == null) {
            return null;
        }
        EnterpriseSubjectVO enterpriseSubjectVo = convertEnterpriseSubjectVo(enterpriseSubject);
        return enhanceResult(enterpriseSubjectVo);
    }
}
