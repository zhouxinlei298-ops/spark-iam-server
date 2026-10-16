package org.apollo.oauth.administration.organization.application.service;

import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apollo.oauth.administration.organization.application.convert.EnterpriseAuthConvert;
import org.apollo.oauth.administration.organization.application.model.EnterpriseAuthDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseAuthSaveDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseAuthUpdateDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseAuthVO;
import org.apollo.oauth.administration.organization.application.service.EnterpriseAuthService;
import org.apollo.oauth.administration.organization.domain.repository.EnterpriseAuthRepository;
import org.apollo.oauth.administration.organization.infrastructure.entity.EnterpriseAuth;
import org.apollo.oauth.administration.protection.domain.model.ProtectedFieldCode;
import org.apollo.oauth.administration.protection.domain.model.ProtectionOwnerType;
import org.apollo.oauth.administration.shared.application.port.CurrentTenantProvider;
import org.apollo.oauth.protection.operation.ProtectionWritePlan;
import org.apollo.oauth.protection.operation.UserCenterProtectionOperations;
import org.apollo.oauth.protection.operation.UserCenterWriteOutcome;
import org.apollo.protection.sdk.spring.ProtectedOperation;
import org.apollo.protection.sdk.spring.ProtectedQueryCriteriaApplier;
import org.apollo.protection.sdk.spring.ProtectedQueryCriteriaHolder;
import org.apollo.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 企业认证信息 服务实现类
 * </p>
 *
 * @author lianghaibo
 * @since 2023-11-14
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EnterpriseAuthServiceImpl implements EnterpriseAuthService {

    private final EnterpriseAuthRepository enterpriseAuthRepository;
    private final UserCenterProtectionOperations userCenterProtectionOperations;
    private final ProtectedQueryCriteriaApplier<QueryWrapper<?>> protectedQueryCriteriaApplier;
    private final CurrentTenantProvider currentTenantProvider;

    /**
     * 分页条件查询
     *
     * @param enterpriseAuthDto: 企业认证信息DTO对象
     * @param page:              分页入参
     * @return Page<EnterpriseAuthVO>
     * @author lianghaibo
     * @since 2023-11-14
     */
    @Override
    @ProtectedOperation(ownerType = ProtectionOwnerType.Code.ENTERPRISE_AUTH, query = true)
    public Page<EnterpriseAuthVO> page(Page<EnterpriseAuth> page, EnterpriseAuthDTO enterpriseAuthDto) {
        queryPageCheck(enterpriseAuthDto);
        EnterpriseAuth enterpriseAuth = clearProtectedQueryColumns(convertPageQueryEnterpriseAuth(enterpriseAuthDto));
        QueryWrapper<EnterpriseAuth> queryWrapper = new QueryWrapper<>(enterpriseAuth);
        buildPageQueryWrapper(enterpriseAuth, queryWrapper);
        applyProtectedQueryCriteria(queryWrapper);
        Page<EnterpriseAuth> enterpriseAuthPage = enterpriseAuthRepository.page(page, queryWrapper);
        return enhancePageResult(convertEnterpriseAuthVoPage(enterpriseAuthPage));
    }

    /**
     * 分页条件检查
     *
     * @param enterpriseAuthDto: 企业认证信息DTO对象
     * @author lianghaibo
     * @since 2023-11-14
     */
    private void queryPageCheck(EnterpriseAuthDTO enterpriseAuthDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param enterpriseAuthDto: 企业认证信息DTO对象
     * @return EnterpriseAuth
     * @author lianghaibo
     * @since 2023-11-14
     */
    private EnterpriseAuth convertPageQueryEnterpriseAuth(EnterpriseAuthDTO enterpriseAuthDto) {
        return EnterpriseAuthConvert.INSTANCE.convertEnterpriseAuth(enterpriseAuthDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param enterpriseAuth: 企业认证信息
     * @param queryWrapper:   查询Wrapper
     * @author lianghaibo
     * @since 2023-11-14
     */
    private void buildPageQueryWrapper(EnterpriseAuth enterpriseAuth, QueryWrapper<EnterpriseAuth> queryWrapper) {
        queryWrapper.orderByDesc("created_at");
    }

    /**
     * 分页,增强返回参数追加
     *
     * @param enterpriseAuthVoPage: 分页显示VO
     * @return Page<EnterpriseAuth>
     * @author lianghaibo
     * @since 2023-11-14
     */
    private Page<EnterpriseAuthVO> enhancePageResult(Page<EnterpriseAuthVO> enterpriseAuthVoPage) {
        enterpriseAuthVoPage.getRecords().forEach(enterpriseAuthVo -> {
        });
        return enterpriseAuthVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page: 分页显示VO
     * @return Page<EnterpriseAuth>
     * @author lianghaibo
     * @since 2023-11-14
     */
    private Page<EnterpriseAuthVO> convertEnterpriseAuthVoPage(Page<EnterpriseAuth> page) {
        return EnterpriseAuthConvert.INSTANCE.convertEnterpriseAuthVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param enterpriseAuthDto: 企业认证信息DTO对象
     * @return List<EnterpriseAuthVO>
     * @author lianghaibo
     * @since 2023-11-14
     */
    @Override
    @ProtectedOperation(ownerType = ProtectionOwnerType.Code.ENTERPRISE_AUTH, query = true)
    public List<EnterpriseAuthVO> list(EnterpriseAuthDTO enterpriseAuthDto) {
        queryListCheck(enterpriseAuthDto);
        EnterpriseAuth enterpriseAuth = clearProtectedQueryColumns(convertEnterpriseAuthListQuery(enterpriseAuthDto));
        QueryWrapper<EnterpriseAuth> queryWrapper = new QueryWrapper<>(enterpriseAuth);
        buildListQueryWrapper(enterpriseAuth, queryWrapper);
        applyProtectedQueryCriteria(queryWrapper);
        List<EnterpriseAuth> enterpriseAuthList = enterpriseAuthRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<EnterpriseAuthVO> enterpriseAuthVoList = convertEnterpriseAuthVoList(enterpriseAuthList);
        return enhanceListResult(enterpriseAuthVoList);
    }

    /**
     * 集合条件检查
     *
     * @param enterpriseAuthDto: 企业认证信息DTO对象
     * @author lianghaibo
     * @since 2023-11-14
     */
    private void queryListCheck(EnterpriseAuthDTO enterpriseAuthDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param enterpriseAuthDto: 企业认证信息DTO对象
     * @return Page<EnterpriseAuth>
     * @author lianghaibo
     * @since 2023-11-14
     */
    private EnterpriseAuth convertEnterpriseAuthListQuery(EnterpriseAuthDTO enterpriseAuthDto) {
        return EnterpriseAuthConvert.INSTANCE.convertEnterpriseAuth(enterpriseAuthDto);
    }

    private EnterpriseAuth clearProtectedQueryColumns(EnterpriseAuth enterpriseAuth) {
        if (enterpriseAuth != null) {
            enterpriseAuth.setApplyUserPhone(null);
        }
        return enterpriseAuth;
    }

    private void applyProtectedQueryCriteria(QueryWrapper<EnterpriseAuth> queryWrapper) {
        protectedQueryCriteriaApplier.apply(ProtectionOwnerType.ENTERPRISE_AUTH.getCode(), queryWrapper,
                ProtectedQueryCriteriaHolder.get());
    }

    /**
     * 构建列表查询条件
     *
     * @param enterpriseAuth: 企业认证信息
     * @param queryWrapper:   查询Wrapper
     * @author lianghaibo
     * @since 2023-11-14
     */
    private void buildListQueryWrapper(EnterpriseAuth enterpriseAuth, QueryWrapper<EnterpriseAuth> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param enterpriseAuthList: 企业认证信息列表
     * @return List<EnterpriseAuthVO>
     * @author lianghaibo
     * @since 2023-11-14
     */
    public List<EnterpriseAuthVO> convertEnterpriseAuthVoList(List<EnterpriseAuth> enterpriseAuthList) {
        return EnterpriseAuthConvert.INSTANCE.convertEnterpriseAuthVoList(enterpriseAuthList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param enterpriseAuthVoList: 企业认证信息VO列表
     * @return List<EnterpriseAuth>
     * @author lianghaibo
     * @since 2023-11-14
     */
    private List<EnterpriseAuthVO> enhanceListResult(List<EnterpriseAuthVO> enterpriseAuthVoList) {
        enterpriseAuthVoList.forEach(enterpriseAuthVo -> {
        });
        return enterpriseAuthVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id: id
     * @return EnterpriseAuthVO
     * @author lianghaibo
     * @since 2023-11-14
     */
    @Override
    @ProtectedOperation(ownerType = ProtectionOwnerType.Code.ENTERPRISE_AUTH)
    public EnterpriseAuthVO getById(Long id) {
        EnterpriseAuth enterpriseAuth = enterpriseAuthRepository.getById(id);
        EnterpriseAuthVO enterpriseAuthVo = convertEnterpriseAuthVo(enterpriseAuth);
        return enhanceResult(enterpriseAuthVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param enterpriseAuth: 企业认证信息
     * @return EnterpriseAuthVO
     * @author lianghaibo
     * @since 2023-11-14
     */
    private EnterpriseAuthVO convertEnterpriseAuthVo(EnterpriseAuth enterpriseAuth) {
        return EnterpriseAuthConvert.INSTANCE.convertEnterpriseAuthVo(enterpriseAuth);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param enterpriseAuthVo: 企业认证信息VO
     * @return EnterpriseAuth
     * @author lianghaibo
     * @since 2023-11-14
     */
    private EnterpriseAuthVO enhanceResult(EnterpriseAuthVO enterpriseAuthVo) {
        return enterpriseAuthVo;
    }

    /**
     * 新增企业认证信息
     *
     * @param enterpriseAuthSaveDto 企业认证信息新增对象
     * @return boolean
     * @author lianghaibo
     * @since 2023-11-14
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(EnterpriseAuthSaveDTO enterpriseAuthSaveDto) {
        saveCheck(enterpriseAuthSaveDto);
        EnterpriseAuth enterpriseAuth = convertEnterpriseAuthSaveModel(enterpriseAuthSaveDto);
        enterpriseAuth.setId(enterpriseAuth.getId() == null ? IdUtil.getSnowflakeNextId() : enterpriseAuth.getId());
        String tenantId = currentTenantProvider.currentTenantId();
        ArgumentAssert.notEmpty(tenantId, "租户不能为空");
        enterpriseAuth.setTenantId(tenantId);
        UserCenterWriteOutcome<Boolean> outcome = userCenterProtectionOperations.save(
                enterpriseAuth, tenantId, enterpriseAuth.getId(), command -> {
                    if (!enterpriseAuthRepository.save(enterpriseAuth)) {
                        throw new IllegalStateException("企业认证信息保存失败");
                    }
                    return Boolean.TRUE;
                });
        return Boolean.TRUE.equals(outcome.getValue());
    }

    /**
     * 保存检查
     *
     * @param enterpriseAuthSaveDto: 企业认证信息保存Dto
     * @author lianghaibo
     * @since 2023-11-14
     */
    private void saveCheck(EnterpriseAuthSaveDTO enterpriseAuthSaveDto) {
//        EnterpriseAuth enterpriseAuth = enterpriseAuthRepository.getOne(Wrappers.lambdaQuery(EnterpriseAuth.class)
//                .eq(EnterpriseAuth::getSocialCreditCode, enterpriseAuthSaveDto.getSocialCreditCode()));
//        ArgumentAssert.isNull(enterpriseAuth, "当前企业认证申请记录已存在，请不要重新申请");

    }

    /**
     * 新增模型转换
     *
     * @param enterpriseAuthSaveDto: 企业认证信息保存Dto
     * @return EnterpriseAuth
     * @author lianghaibo
     * @since 2023-11-14
     */
    private EnterpriseAuth convertEnterpriseAuthSaveModel(EnterpriseAuthSaveDTO enterpriseAuthSaveDto) {
        return EnterpriseAuthConvert.INSTANCE.convertEnterpriseAuth(enterpriseAuthSaveDto);
    }

    /**
     * 修改企业认证信息
     *
     * @param enterpriseAuthUpdateDto 企业认证信息修改Dto
     * @return boolean
     * @author lianghaibo
     * @since 2023-11-14
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(EnterpriseAuthUpdateDTO enterpriseAuthUpdateDto) {
        updateCheck(enterpriseAuthUpdateDto);
        EnterpriseAuth enterpriseAuth = convertUpdateEnterpriseAuthModel(enterpriseAuthUpdateDto);
        EnterpriseAuth current = enterpriseAuthRepository.getById(enterpriseAuth.getId());
        ArgumentAssert.notNull(current, "企业认证信息不存在");
        enterpriseAuth.setTenantId(current.getTenantId());
        UserCenterWriteOutcome<Boolean> outcome = userCenterProtectionOperations.update(
                enterpriseAuth, current.getTenantId(), enterpriseAuth.getId(), enterpriseAuthUpdateDto.getProtectedClearFieldCodes(),
                command -> {
                    if (!updateEnterpriseAuth(enterpriseAuth, command.getWritePlan())) {
                        throw new IllegalStateException("企业认证信息更新失败");
                    }
                    return Boolean.TRUE;
                });
        return Boolean.TRUE.equals(outcome.getValue());
    }

    /**
     * 更新检查
     *
     * @param enterpriseAuthUpdateDto: 企业认证信息更新对象
     * @author lianghaibo
     * @since 2023-11-14
     */
    private void updateCheck(EnterpriseAuthUpdateDTO enterpriseAuthUpdateDto) {

    }

    /**
     * 构建修改条件
     *
     * @param enterpriseAuth: 企业认证信息
     * @param updateWrapper:  更新Wrapper
     * @author lianghaibo
     * @since 2023-11-14
     */
    private void buildUpdateWrapper(EnterpriseAuth enterpriseAuth, LambdaUpdateWrapper<EnterpriseAuth> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(EnterpriseAuth::getId, enterpriseAuth.getId());
    }

    private boolean updateEnterpriseAuth(EnterpriseAuth enterpriseAuth, ProtectionWritePlan plan) {
        if (!plan.shouldWrite(ProtectedFieldCode.ENTERPRISE_AUTH_APPLY_USER_PHONE)) {
            enterpriseAuth.setApplyUserPhone(null);
        }
        LambdaUpdateWrapper<EnterpriseAuth> updateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(enterpriseAuth, updateWrapper);
        if (!enterpriseAuthRepository.update(enterpriseAuth, updateWrapper)) {
            return false;
        }
        if (!plan.shouldClear(ProtectedFieldCode.ENTERPRISE_AUTH_APPLY_USER_PHONE)) {
            return true;
        }
        LambdaUpdateWrapper<EnterpriseAuth> clearWrapper = new LambdaUpdateWrapper<>();
        clearWrapper.eq(EnterpriseAuth::getId, enterpriseAuth.getId());
        clearWrapper.set(EnterpriseAuth::getApplyUserPhone, null);
        return enterpriseAuthRepository.update(null, clearWrapper);
    }

    /**
     * 修改模型转换
     *
     * @param enterpriseAuthUpdateDto: 企业认证信息更新对象
     * @return EnterpriseAuth
     * @author lianghaibo
     * @since 2023-11-14
     */
    public EnterpriseAuth convertUpdateEnterpriseAuthModel(EnterpriseAuthUpdateDTO enterpriseAuthUpdateDto) {
        ArgumentAssert.notNull(enterpriseAuthUpdateDto.getId(), "ID不能为空");
        return EnterpriseAuthConvert.INSTANCE.convertEnterpriseAuth(enterpriseAuthUpdateDto);
    }

    /**
     * 删除
     *
     * @param id: id
     * @return boolean
     * @author lianghaibo
     * @since 2023-11-14
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        EnterpriseAuth enterpriseAuth = enterpriseAuthRepository.getById(id);
        if (enterpriseAuth == null) {
            return false;
        }
        return userCenterProtectionOperations.delete(enterpriseAuth.getTenantId(),
                ProtectionOwnerType.ENTERPRISE_AUTH.getCode(), id, command -> enterpriseAuthRepository.removeById(command.getOwnerId()));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @ProtectedOperation(ownerType = ProtectionOwnerType.Code.ENTERPRISE_AUTH)
    public EnterpriseAuthVO getByUserId(Long userId) {
        EnterpriseAuth enterpriseAuth = enterpriseAuthRepository.getOne(Wrappers.lambdaQuery(EnterpriseAuth.class)
                .eq(EnterpriseAuth::getUserId, userId));
        EnterpriseAuthVO enterpriseAuthVo = convertEnterpriseAuthVo(enterpriseAuth);
        return enhanceResult(enterpriseAuthVo);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @ProtectedOperation(ownerType = ProtectionOwnerType.Code.ENTERPRISE_AUTH)
    public EnterpriseAuthVO getBySocialCode(String socialCode) {
        EnterpriseAuth enterpriseAuth = enterpriseAuthRepository.getOne(Wrappers.lambdaQuery(EnterpriseAuth.class)
                .eq(EnterpriseAuth::getSocialCreditCode, socialCode));
        EnterpriseAuthVO enterpriseAuthVo = convertEnterpriseAuthVo(enterpriseAuth);
        return enhanceResult(enterpriseAuthVo);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @ProtectedOperation(ownerType = ProtectionOwnerType.Code.ENTERPRISE_AUTH)
    public List<EnterpriseAuthVO> getEnterpriseAuthListBySocialCode(String socialCode) {
        List<EnterpriseAuth> enterpriseAuthList = enterpriseAuthRepository.list(Wrappers.lambdaQuery(EnterpriseAuth.class)
                .eq(EnterpriseAuth::getSocialCreditCode, socialCode));
        List<EnterpriseAuthVO> enterpriseAuthVoList = convertEnterpriseAuthVoList(enterpriseAuthList);
        return enhanceListResult(enterpriseAuthVoList);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @ProtectedOperation(ownerType = ProtectionOwnerType.Code.ENTERPRISE_AUTH)
    public List<EnterpriseAuthVO> getEnterpriseAuthListByUserId(Long userId) {
        List<EnterpriseAuth> enterpriseAuthList = enterpriseAuthRepository.list(Wrappers.lambdaQuery(EnterpriseAuth.class)
                .eq(EnterpriseAuth::getUserId, userId));
        List<EnterpriseAuthVO> enterpriseAuthVoList = convertEnterpriseAuthVoList(enterpriseAuthList);
        return enhanceListResult(enterpriseAuthVoList);
    }
}
