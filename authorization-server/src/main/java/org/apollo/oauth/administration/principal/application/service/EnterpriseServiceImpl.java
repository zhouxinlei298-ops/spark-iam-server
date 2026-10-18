package org.apollo.oauth.administration.principal.application.service;

import cn.hutool.core.util.IdUtil;
import com.alibaba.fastjson.JSONArray;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.google.common.collect.Lists;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;
import javax.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.principal.application.model.*;
import org.apollo.oauth.administration.principal.domain.repository.*;
import org.apollo.oauth.administration.principal.infrastructure.entity.*;
import org.apollo.oauth.administration.oauth.application.model.*;
import org.apollo.oauth.administration.oauth.domain.repository.*;
import org.apollo.oauth.administration.oauth.infrastructure.entity.*;
import org.apollo.oauth.administration.principal.application.convert.UserConvert;
import org.apollo.oauth.administration.principal.application.model.*;
import org.apollo.oauth.administration.principal.application.model.UserVO;
import org.apollo.oauth.administration.principal.domain.repository.*;
import org.apollo.oauth.administration.principal.infrastructure.entity.*;
import org.apollo.oauth.administration.principal.application.convert.EnterpriseConvert;
import org.apollo.oauth.administration.principal.application.model.*;
import org.apollo.oauth.administration.principal.application.model.EnterpriseVO;
import org.apollo.oauth.administration.principal.application.service.EnterpriseService;
import org.apollo.oauth.administration.principal.domain.repository.*;
import org.apollo.oauth.administration.principal.infrastructure.entity.*;
import org.apollo.oauth.administration.authentication.application.model.*;
import org.apollo.oauth.administration.oauth.application.model.*;
import org.apollo.oauth.administration.platform.application.model.*;
import org.apollo.oauth.administration.platform.domain.repository.*;
import org.apollo.oauth.administration.platform.infrastructure.entity.*;
import org.apollo.oauth.administration.platform.domain.model.ProtectedFieldCode;
import org.apollo.oauth.administration.platform.domain.model.ProtectionOwnerType;
import org.apollo.oauth.administration.shared.application.port.CurrentTenantProvider;
import org.apollo.oauth.administration.shared.domain.constant.enums.RelationTypeEnum;
import org.apollo.oauth.administration.principal.application.model.*;
import org.apollo.oauth.administration.principal.domain.repository.*;
import org.apollo.oauth.administration.principal.infrastructure.entity.*;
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
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 企业信息表 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-06-02
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EnterpriseServiceImpl implements EnterpriseService {

    private final EnterpriseRepository enterpriseRepository;
    private final EnterpriseQualificationRepository enterpriseQualificationRepository;
    private final UserRepository userRepository;
    private final AreaRepository areaRepository;
    private final EnterpriseAuthRepository enterpriseAuthRepository;
    private final UserRoleRelationRepository userRoleRelationRepository;
    private final org.apollo.oauth.administration.principal.domain.query.EnterpriseMemberQuery enterpriseMemberQuery;
    private final UserCenterProtectionOperations userCenterProtectionOperations;
    private final ProtectedQueryCriteriaApplier<QueryWrapper<?>> protectedQueryCriteriaApplier;
    private final CurrentTenantProvider currentTenantProvider;

    /**
     * 分页条件查询
     *
     * @param enterpriseDto: 企业信息表DTO对象
     * @param page:          分页入参
     * @return Page<EnterpriseVO>
     * @author zhouxinlei
     * @since 2023-06-02
     */
    @Override
    @ProtectedOperation(ownerType = ProtectionOwnerType.Code.ENTERPRISE, query = true)
    public Page<EnterpriseVO> page(Page<Enterprise> page, EnterpriseDTO enterpriseDto) {
        queryPageCheck(enterpriseDto);
        Enterprise enterprise = convertPageQueryEnterprise(enterpriseDto);
        QueryWrapper<Enterprise> queryWrapper = new QueryWrapper<>();
        buildPageQueryWrapper(enterprise, queryWrapper);
        if (CollectionUtils.isNotEmpty(enterpriseDto.getSocialCreditCodeList())) {
            queryWrapper.lambda().in(Enterprise::getSocialCreditCode, enterpriseDto.getSocialCreditCodeList());
        }
        queryWrapper.lambda().ge(ObjectUtils.isNotEmpty(enterpriseDto.getIntegrityScoreStart()),
                Enterprise::getIntegrityScore, enterpriseDto.getIntegrityScoreStart());
        queryWrapper.lambda().le(ObjectUtils.isNotEmpty(enterpriseDto.getIntegrityScoreEnd()),
                Enterprise::getIntegrityScore, enterpriseDto.getIntegrityScoreEnd());
        applyProtectedQueryCriteria(queryWrapper);
        Page<Enterprise> enterprisePage = enterpriseRepository.page(page, queryWrapper);
        return enhancePageResult(convertEnterpriseVoPage(enterprisePage));
    }

    /**
     * 分页条件检查
     *
     * @param enterpriseDto: 企业信息表DTO对象
     * @author zhouxinlei
     * @since 2023-06-02
     */
    private void queryPageCheck(EnterpriseDTO enterpriseDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param enterpriseDto: 企业信息表DTO对象
     * @return Enterprise
     * @author zhouxinlei
     * @since 2023-06-02
     */
    private Enterprise convertPageQueryEnterprise(EnterpriseDTO enterpriseDto) {
        return clearProtectedQueryColumns(EnterpriseConvert.INSTANCE.convertEnterprise(enterpriseDto));
    }

    /**
     * 构建分页查询条件
     *
     * @param enterprise:   企业信息表
     * @param queryWrapper: 查询Wrapper
     * @author zhouxinlei
     * @since 2023-06-02
     */
    private void buildPageQueryWrapper(Enterprise enterprise, QueryWrapper<Enterprise> queryWrapper) {
        queryWrapper.lambda()
                .like(StringUtils.isNotEmpty(enterprise.getMainRoles()),
                        Enterprise::getMainRoles, enterprise.getMainRoles())
                .like(StringUtils.isNotEmpty(enterprise.getEnterpriseName()),
                        Enterprise::getEnterpriseName, enterprise.getEnterpriseName())
                .eq(StringUtils.isNotEmpty(enterprise.getSocialCreditCode()),
                        Enterprise::getSocialCreditCode, enterprise.getSocialCreditCode())
                .eq(null != enterprise.getRegisterSource(),
                        Enterprise::getRegisterSource, enterprise.getRegisterSource())
                .like(StringUtils.isNotEmpty(enterprise.getEnterpriseType()), Enterprise::getEnterpriseType, enterprise.getEnterpriseType())
                .orderByDesc(Enterprise::getCreatedAt);

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param enterpriseVoPage: 分页显示VO
     * @return Page<Enterprise>
     * @author zhouxinlei
     * @since 2023-06-02
     */
    private Page<EnterpriseVO> enhancePageResult(Page<EnterpriseVO> enterpriseVoPage) {
        enterpriseVoPage.getRecords().forEach(enterpriseVo -> {
            String registerAreaName = "";
            if (StringUtils.isNotEmpty(enterpriseVo.getProvinceName())) {
                registerAreaName = registerAreaName.concat(enterpriseVo.getProvinceName());
            }
            if (StringUtils.isNotEmpty(enterpriseVo.getCityName())) {
                registerAreaName = registerAreaName.concat(enterpriseVo.getCityName());
            }
            if (StringUtils.isNotEmpty(enterpriseVo.getAreaName())) {
                registerAreaName = registerAreaName.concat(enterpriseVo.getAreaName());
            }
            enterpriseVo.setRegisterAreaName(registerAreaName);
        });
        return enterpriseVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page: 分页显示VO
     * @return Page<Enterprise>
     * @author zhouxinlei
     * @since 2023-06-02
     */
    private Page<EnterpriseVO> convertEnterpriseVoPage(Page<Enterprise> page) {
        return EnterpriseConvert.INSTANCE.convertEnterpriseVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param enterpriseDto: 企业信息表DTO对象
     * @return List<EnterpriseVO>
     * @author zhouxinlei
     * @since 2023-06-02
     */
    @Override
    @ProtectedOperation(ownerType = ProtectionOwnerType.Code.ENTERPRISE, query = true)
    public List<EnterpriseVO> list(EnterpriseDTO enterpriseDto) {
        return findList(enterpriseDto, false);
    }

    /** 普通管理展示列表，数据库最多返回500条；完整集合仍使用原list契约。 */
    @Override
    @ProtectedOperation(ownerType = ProtectionOwnerType.Code.ENTERPRISE, query = true)
    public List<EnterpriseVO> listForManagement(EnterpriseDTO enterpriseDto) {
        return findList(enterpriseDto, true);
    }

    private List<EnterpriseVO> findList(EnterpriseDTO enterpriseDto, boolean managementList) {
        queryListCheck(enterpriseDto);
        Enterprise enterprise = convertEnterpriseListQuery(enterpriseDto);
        QueryWrapper<Enterprise> queryWrapper = new QueryWrapper<>();
        buildListQueryWrapper(enterprise, queryWrapper);
        if (CollectionUtils.isNotEmpty(enterpriseDto.getSocialCreditCodeList())) {
            queryWrapper.lambda().in(Enterprise::getSocialCreditCode, enterpriseDto.getSocialCreditCodeList());
        }
        if (ObjectUtils.isNotEmpty(enterpriseDto.getQueryDate())) {
            queryWrapper.lambda().ge(Enterprise::getCreatedAt, enterpriseDto.getQueryDate().atStartOfDay());
            queryWrapper.lambda().le(Enterprise::getCreatedAt, enterpriseDto.getQueryDate().atTime(23, 59, 59));
        }
        queryWrapper.lambda().ge(ObjectUtils.isNotEmpty(enterpriseDto.getIntegrityScoreStart()),
                Enterprise::getIntegrityScore, enterpriseDto.getIntegrityScoreStart());
        queryWrapper.lambda().le(ObjectUtils.isNotEmpty(enterpriseDto.getIntegrityScoreEnd()),
                Enterprise::getIntegrityScore, enterpriseDto.getIntegrityScoreEnd());

        applyProtectedQueryCriteria(queryWrapper);
        boolean hasCondition = !queryWrapper.getExpression().getNormal().isEmpty();
        List<Enterprise> enterpriseList;
        if (managementList || hasCondition) {
            if (managementList) {
                queryWrapper.last(QueryLimiter.listLimitSql());
            }
            enterpriseList = enterpriseRepository.list(queryWrapper);
        } else {
            enterpriseList = enterpriseRepository.cacheList();
        }
        List<EnterpriseVO> enterpriseVoList = convertEnterpriseVoList(enterpriseList);
        return enhanceListResult(enterpriseVoList);
    }

    /**
     * 集合条件检查
     *
     * @param enterpriseDto: 企业信息表DTO对象
     * @author zhouxinlei
     * @since 2023-06-02
     */
    private void queryListCheck(EnterpriseDTO enterpriseDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param enterpriseDto: 企业信息表DTO对象
     * @return Page<Enterprise>
     * @author zhouxinlei
     * @since 2023-06-02
     */
    private Enterprise convertEnterpriseListQuery(EnterpriseDTO enterpriseDto) {
        return clearProtectedQueryColumns(EnterpriseConvert.INSTANCE.convertEnterprise(enterpriseDto));
    }

    private Enterprise clearProtectedQueryColumns(Enterprise enterprise) {
        if (enterprise != null) {
            enterprise.setLegalPersonIdNumber(null).setLegalPersonPhone(null)
                    .setContactPhone(null).setContactEmail(null);
        }
        return enterprise;
    }

    private void applyProtectedQueryCriteria(QueryWrapper<Enterprise> queryWrapper) {
        protectedQueryCriteriaApplier.apply(ProtectionOwnerType.ENTERPRISE.getCode(), queryWrapper,
                ProtectedQueryCriteriaHolder.get());
    }

    /**
     * 构建列表查询条件
     *
     * @param enterprise:   企业信息表
     * @param queryWrapper: 查询Wrapper
     * @author zhouxinlei
     * @since 2023-06-02
     */
    private void buildListQueryWrapper(Enterprise enterprise, QueryWrapper<Enterprise> queryWrapper) {
        queryWrapper.lambda()
                .like(StringUtils.isNotEmpty(enterprise.getEnterpriseName()),
                        Enterprise::getEnterpriseName, enterprise.getEnterpriseName())
                .eq(null != enterprise.getRegisterSource(),
                        Enterprise::getRegisterSource, enterprise.getRegisterSource())
                .eq(StringUtils.isNotEmpty(enterprise.getSocialCreditCode()),
                        Enterprise::getSocialCreditCode, enterprise.getSocialCreditCode());
    }

    /**
     * 列表显示模型转换
     *
     * @param enterpriseList: 企业信息表列表
     * @return List<EnterpriseVO>
     * @author zhouxinlei
     * @since 2023-06-02
     */
    public List<EnterpriseVO> convertEnterpriseVoList(List<Enterprise> enterpriseList) {
        return EnterpriseConvert.INSTANCE.convertEnterpriseVoList(enterpriseList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param enterpriseVoList: 企业信息表VO列表
     * @return List<Enterprise>
     * @author zhouxinlei
     * @since 2023-06-02
     */
    private List<EnterpriseVO> enhanceListResult(List<EnterpriseVO> enterpriseVoList) {
        enterpriseVoList.forEach(enterpriseVo -> {
        });
        return enterpriseVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id: id
     * @return EnterpriseVO
     * @author zhouxinlei
     * @since 2023-06-02
     */
    @Override
    @ProtectedOperation(ownerType = ProtectionOwnerType.Code.ENTERPRISE)
    public EnterpriseVO getById(Long id) {
        Enterprise enterprise = enterpriseRepository.getByIdCache(id);
        EnterpriseVO enterpriseVo = convertEnterpriseVo(enterprise);
        return enhanceResult(enterpriseVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param enterprise: 企业信息表
     * @return EnterpriseVO
     * @author zhouxinlei
     * @since 2023-06-02
     */
    private EnterpriseVO convertEnterpriseVo(Enterprise enterprise) {
        return EnterpriseConvert.INSTANCE.convertEnterpriseVo(enterprise);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param enterpriseVo: 企业信息表VO
     * @return Enterprise
     * @author zhouxinlei
     * @since 2023-06-02
     */
    private EnterpriseVO enhanceResult(EnterpriseVO enterpriseVo) {
        if (ObjectUtils.isNotEmpty(enterpriseVo)) {
            List<String> businessLicenseDateList = Lists.newArrayList();
            if (ObjectUtils.isNotEmpty(enterpriseVo.getBusinessLicenseStartDate())) {
                businessLicenseDateList.add(enterpriseVo.getBusinessLicenseStartDate().format(DateTimeFormatter.ISO_LOCAL_DATE));
            }
            if (ObjectUtils.isNotEmpty(enterpriseVo.getBusinessLicenseEndDate())) {
                businessLicenseDateList.add(enterpriseVo.getBusinessLicenseEndDate().format(DateTimeFormatter.ISO_LOCAL_DATE));
            }
            enterpriseVo.setBusinessLicenseDateList(businessLicenseDateList);
        }
        return enterpriseVo;
    }

    /**
     * 新增企业信息表
     *
     * @param enterpriseSaveDto 企业信息表新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2023-06-02
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(EnterpriseSaveDTO enterpriseSaveDto) {
        saveCheck(enterpriseSaveDto);
        Enterprise enterprise = convertEnterpriseSaveModel(enterpriseSaveDto);
        return saveEnterpriseWithProtection(enterprise);
    }

    /**
     * 保存检查
     *
     * @param enterpriseSaveDto: 企业信息表保存Dto
     * @author zhouxinlei
     * @since 2023-06-02
     */
    private void saveCheck(EnterpriseSaveDTO enterpriseSaveDto) {
        String socialCreditCode = enterpriseSaveDto.getSocialCreditCode();
        long count = enterpriseRepository.count(new LambdaQueryWrapper<Enterprise>()
                .eq(Enterprise::getSocialCreditCode, socialCreditCode));
        ArgumentAssert.isFalse(count > 0, "统一社会信用代码重复");
    }

    /**
     * 新增模型转换
     *
     * @param enterpriseSaveDto: 企业信息表保存Dto
     * @return Enterprise
     * @author zhouxinlei
     * @since 2023-06-02
     */
    private Enterprise convertEnterpriseSaveModel(EnterpriseSaveDTO enterpriseSaveDto) {
        Enterprise enterprise = EnterpriseConvert.INSTANCE.convertEnterprise(enterpriseSaveDto);
        String areaCode = enterpriseSaveDto.getAreaCode();
        if (StringUtils.isEmpty(areaCode)) {
            return enterprise;
        }
        String cityCode = enterpriseSaveDto.getCityCode();
        String provinceCode = enterpriseSaveDto.getProvinceCode();
        if (StringUtils.isEmpty(cityCode)) {
            Area area = areaRepository.getAreaByCode(areaCode);
            ArgumentAssert.notNull(area, "地区不存在，企业保存失败");
            cityCode = area.getPid();
            enterprise.setCityCode(cityCode);
        }
        if (StringUtils.isEmpty(provinceCode)) {
            Area area = areaRepository.getAreaByCode(cityCode);
            ArgumentAssert.notNull(area, "地区不存在，企业保存失败");
            provinceCode = area.getPid();
            enterprise.setProvinceCode(provinceCode);
        }
        List<String> businessLicenseDateList = enterpriseSaveDto.getBusinessLicenseDateList();
        if (CollectionUtils.isNotEmpty(businessLicenseDateList)) {
            String start = businessLicenseDateList.get(0);
            String end = businessLicenseDateList.get(1);
            LocalDate startDate = LocalDate.parse(start);
            LocalDate endDate = LocalDate.parse(end);
            enterprise.setBusinessLicenseStartDate(startDate);
            enterprise.setBusinessLicenseEndDate(endDate);
        }
        return enterprise;
    }

    private boolean saveEnterpriseWithProtection(Enterprise enterprise) {
        enterprise.setId(enterprise.getId() == null ? IdUtil.getSnowflakeNextId() : enterprise.getId());
        String tenantId = currentTenantProvider.currentTenantId();
        ArgumentAssert.notEmpty(tenantId, "租户不能为空");
        enterprise.setTenantId(tenantId);
        UserCenterWriteOutcome<Boolean> outcome = userCenterProtectionOperations.save(enterprise, tenantId, enterprise.getId(), command -> {
            if (!enterpriseRepository.save(enterprise)) {
                throw new IllegalStateException("企业保存失败");
            }
            return Boolean.TRUE;
        });
        return Boolean.TRUE.equals(outcome.getValue());
    }

    private boolean updateEnterpriseWithProtection(Enterprise enterprise, Collection<String> protectedClearFieldCodes) {
        UserCenterWriteOutcome<Boolean> outcome = userCenterProtectionOperations.update(
                enterprise, enterprise.getTenantId(), enterprise.getId(), protectedClearFieldCodes,
                command -> {
                    if (!updateEnterprise(enterprise, command.getWritePlan())) {
                        throw new IllegalStateException("企业信息更新失败");
                    }
                    return Boolean.TRUE;
                });
        return Boolean.TRUE.equals(outcome.getValue());
    }

    private boolean updateEnterprise(Enterprise enterprise, ProtectionWritePlan plan) {
        // updateById 保留目标项目的部分更新语义，并在保留掩码上遵循 NOT_NULL。
        if (!enterpriseRepository.updateById(enterprise)) {
            return false;
        }
        LambdaUpdateWrapper<Enterprise> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(Enterprise::getId, enterprise.getId());
        updateWrapper.set(plan.shouldClear(ProtectedFieldCode.ENTERPRISE_LEGAL_PERSON_ID_NUMBER), Enterprise::getLegalPersonIdNumber, null);
        updateWrapper.set(plan.shouldClear(ProtectedFieldCode.ENTERPRISE_LEGAL_PERSON_PHONE), Enterprise::getLegalPersonPhone, null);
        updateWrapper.set(plan.shouldClear(ProtectedFieldCode.ENTERPRISE_CONTACT_PHONE), Enterprise::getContactPhone, null);
        updateWrapper.set(plan.shouldClear(ProtectedFieldCode.ENTERPRISE_CONTACT_EMAIL), Enterprise::getContactEmail, null);
        boolean hasClear = plan.shouldClear(ProtectedFieldCode.ENTERPRISE_LEGAL_PERSON_ID_NUMBER)
                || plan.shouldClear(ProtectedFieldCode.ENTERPRISE_LEGAL_PERSON_PHONE)
                || plan.shouldClear(ProtectedFieldCode.ENTERPRISE_CONTACT_PHONE)
                || plan.shouldClear(ProtectedFieldCode.ENTERPRISE_CONTACT_EMAIL);
        return !hasClear || enterpriseRepository.update(updateWrapper);
    }

    /**
     * 修改企业信息表
     *
     * @param enterpriseUpdateDto 企业信息表修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2023-06-02
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(EnterpriseUpdateDTO enterpriseUpdateDto) {
        updateCheck(enterpriseUpdateDto);
        Enterprise enterprise = convertUpdateEnterpriseModel(enterpriseUpdateDto);
        Enterprise dbEnterprise = enterpriseRepository.getById(enterpriseUpdateDto.getId());
        ArgumentAssert.notNull(dbEnterprise, "企业信息不存在");
        enterprise.setTenantId(dbEnterprise.getTenantId());
        boolean updated = updateEnterpriseWithProtection(enterprise, enterpriseUpdateDto.getProtectedClearFieldCodes());
        ArgumentAssert.isTrue(updated, "企业信息并发更新失败");
        if (StringUtils.isNotEmpty(enterpriseUpdateDto.getSocialCreditCode())) {

        }
        String beforeEnterpriseName = dbEnterprise.getEnterpriseName();
        String beforeSocialCreditCode = dbEnterprise.getSocialCreditCode();
        String afterEnterpriseName = enterpriseUpdateDto.getEnterpriseName();
        String afterSocialCreditCode = enterpriseUpdateDto.getSocialCreditCode();
        boolean updateEnterpriseNameRelation = StringUtils.isNotEmpty(afterEnterpriseName) && !StringUtils.equals(afterEnterpriseName, beforeEnterpriseName);
        boolean updateSocialCreditCodeRelation = StringUtils.isNotEmpty(afterSocialCreditCode) && !StringUtils.equals(afterSocialCreditCode, beforeSocialCreditCode);
        if (updateSocialCreditCodeRelation || updateEnterpriseNameRelation) {

            // 更新认证信息
            List<EnterpriseAuth> enterpriseAuthList = enterpriseAuthRepository.list(new LambdaQueryWrapper<EnterpriseAuth>()
                    .eq(EnterpriseAuth::getSocialCreditCode, beforeSocialCreditCode));

            if (CollectionUtils.isNotEmpty(enterpriseAuthList)) {
                for (EnterpriseAuth enterpriseAuth : enterpriseAuthList) {
                    LambdaUpdateWrapper<EnterpriseAuth> enterpriseAuthLambdaUpdateWrapper = new LambdaUpdateWrapper<>();
                    enterpriseAuthLambdaUpdateWrapper.set(updateEnterpriseNameRelation, EnterpriseAuth::getEnterpriseName, afterEnterpriseName);
                    enterpriseAuthLambdaUpdateWrapper.set(updateSocialCreditCodeRelation, EnterpriseAuth::getSocialCreditCode, afterSocialCreditCode);
                    enterpriseAuthLambdaUpdateWrapper.eq(EnterpriseAuth::getId, enterpriseAuth.getId());
                    enterpriseAuthRepository.update(enterpriseAuthLambdaUpdateWrapper);
                }
            }

            //更新用户企业绑定信息
            if (updateSocialCreditCodeRelation) {
                List<UserRoleRelation> userRoleRelationList = userRoleRelationRepository.list(new LambdaQueryWrapper<UserRoleRelation>()
                        .eq(UserRoleRelation::getRelationType, RelationTypeEnum.ENTERPRISE.getCode())
                        .eq(UserRoleRelation::getRelationId, beforeSocialCreditCode));
                if (CollectionUtils.isNotEmpty(userRoleRelationList)) {
                    for (UserRoleRelation userRoleRelation : userRoleRelationList) {
                        LambdaUpdateWrapper<UserRoleRelation> userRoleRelationLambdaUpdateWrapper = new LambdaUpdateWrapper<>();
                        userRoleRelationLambdaUpdateWrapper.set(UserRoleRelation::getRelationType, RelationTypeEnum.ENTERPRISE.getCode());
                        userRoleRelationLambdaUpdateWrapper.set(UserRoleRelation::getRelationId, afterSocialCreditCode);
                        userRoleRelationLambdaUpdateWrapper.eq(UserRoleRelation::getId, userRoleRelation.getId());
                        userRoleRelationRepository.update(userRoleRelationLambdaUpdateWrapper);
                    }
                }
            }
        }
        return true;
    }

    /**
     * 更新检查
     *
     * @param enterpriseUpdateDto: 企业信息表更新对象
     * @author zhouxinlei
     * @since 2023-06-02
     */
    private void updateCheck(EnterpriseUpdateDTO enterpriseUpdateDto) {
        ArgumentAssert.notNull(enterpriseUpdateDto.getId(), "企业ID不能为空");
    }

    /**
     * 构建修改条件
     *
     * @param enterprise:    企业信息表
     * @param updateWrapper: 更新Wrapper
     * @author zhouxinlei
     * @since 2023-06-02
     */
    private void buildUpdateWrapper(Enterprise enterprise, LambdaUpdateWrapper<Enterprise> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(StringUtils.isNotEmpty(enterprise.getSocialCreditCode()),
                Enterprise::getSocialCreditCode, enterprise.getSocialCreditCode());
        updateWrapper.eq(Enterprise::getId, enterprise.getId());
    }

    /**
     * 修改模型转换
     *
     * @param enterpriseUpdateDto: 企业信息表更新对象
     * @return Enterprise
     * @author zhouxinlei
     * @since 2023-06-02
     */
    public Enterprise convertUpdateEnterpriseModel(EnterpriseUpdateDTO enterpriseUpdateDto) {
        ArgumentAssert.notNull(enterpriseUpdateDto.getId(), "ID不能为空");
        Enterprise enterprise = EnterpriseConvert.INSTANCE.convertEnterprise(enterpriseUpdateDto);
        String areaCode = enterpriseUpdateDto.getAreaCode();
        if (StringUtils.isEmpty(areaCode)) {
            return enterprise;
        }
        String cityCode = enterpriseUpdateDto.getCityCode();
        String provinceCode = enterpriseUpdateDto.getProvinceCode();
        if (StringUtils.isEmpty(cityCode)) {
            Area area = areaRepository.getAreaByCode(areaCode);
            ArgumentAssert.notNull(area, "地区不存在，企业保存失败");
            cityCode = area.getPid();
            enterprise.setCityCode(cityCode);
        }
        if (StringUtils.isEmpty(provinceCode)) {
            Area area = areaRepository.getAreaByCode(cityCode);
            ArgumentAssert.notNull(area, "地区不存在，企业保存失败");
            provinceCode = area.getPid();
            enterprise.setProvinceCode(provinceCode);
        }
        List<String> businessLicenseDateList = enterpriseUpdateDto.getBusinessLicenseDateList();
        if (CollectionUtils.isNotEmpty(businessLicenseDateList)) {
            String start = businessLicenseDateList.get(0);
            String end = businessLicenseDateList.get(1);
            LocalDate startDate = LocalDate.parse(start);
            LocalDate endDate = LocalDate.parse(end);
            enterprise.setBusinessLicenseStartDate(startDate);
            enterprise.setBusinessLicenseEndDate(endDate);
        }
        return enterprise;
    }

    /**
     * 删除
     *
     * @param id: id
     * @return boolean
     * @author zhouxinlei
     * @since 2023-06-02
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        Enterprise enterprise = enterpriseRepository.getById(id);
        boolean removed = enterpriseRepository.removeById(id);
        if (removed && enterprise != null) {
            userCenterProtectionOperations.removeProtected(enterprise.getTenantId(),
                    ProtectionOwnerType.Code.ENTERPRISE, enterprise.getId());
        }
        return removed;
    }

    /**
     * Excel导入
     *
     * @param multipartFile: 文件
     * @return Integer
     * @author zhouxinlei
     * @since 2023-06-02
     */
    @Override
    public Integer importExcel(MultipartFile multipartFile) {
        return 0;
    }

    /**
     * Excel导出
     *
     * @param enterpriseDto 企业信息表导出DTO
     * @param response      http response
     * @author zhouxinlei
     * @since 2023-06-02
     */
    @Override
    public void exportData(EnterpriseDTO enterpriseDto, HttpServletResponse response) {

    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public void saveEnterpriseAndQualificationBatch(List<EnterpriseAndQualificationSaveDTO> saveDtoList) {
        if (com.baomidou.mybatisplus.core.toolkit.CollectionUtils.isEmpty(saveDtoList)) {
            return;
        }

        // 提取所有社会信用代码
        List<String> socialCreditCodes = saveDtoList.stream()
                .map(EnterpriseAndQualificationSaveDTO::getSocialCreditCode)
                .filter(StringUtils::isNotBlank)
                .distinct()
                .collect(Collectors.toList());

        if (com.baomidou.mybatisplus.core.toolkit.CollectionUtils.isEmpty(socialCreditCodes)) {
            return;
        }

        List<Enterprise> existingEnterprises = enterpriseRepository.list(
                new LambdaUpdateWrapper<Enterprise>()
                        .in(Enterprise::getSocialCreditCode, socialCreditCodes)
        );
        Map<String, Enterprise> existingEnterpriseMap = Optional.ofNullable(existingEnterprises).orElse(Lists.newArrayList()).stream()
                .collect(Collectors.toMap(Enterprise::getSocialCreditCode, e -> e, (e1, e2) -> e1));

        List<Enterprise> enterprisesToSave = new ArrayList<>();
        List<EnterpriseQualification> qualificationsToSave = new ArrayList<>();

        for (EnterpriseAndQualificationSaveDTO dto : saveDtoList) {
            String creditCode = dto.getSocialCreditCode();
            if (StringUtils.isBlank(creditCode) || existingEnterpriseMap.containsKey(creditCode)) {
                continue;
            }

            Enterprise enterprise = EnterpriseConvert.INSTANCE.convertEnterpriseAndQualificationDTO(dto);
            enterprisesToSave.add(enterprise);

            String qualificationJson = dto.getEnterpriseQualificationArray();
            if (StringUtils.isNotBlank(qualificationJson)) {
                List<EnterpriseQualification> parsedList = JSONArray.parseArray(qualificationJson, EnterpriseQualification.class);
                if (com.baomidou.mybatisplus.core.toolkit.CollectionUtils.isNotEmpty(parsedList)) {
                    qualificationsToSave.addAll(parsedList);
                }
            }
        }

        if (CollectionUtils.isNotEmpty(enterprisesToSave)) {
            String tenantId = currentTenantProvider.currentTenantId();
            ArgumentAssert.notEmpty(tenantId, "租户不能为空");
            for (Enterprise enterprise : enterprisesToSave) {
                enterprise.setId(enterprise.getId() == null ? IdUtil.getSnowflakeNextId() : enterprise.getId());
                enterprise.setTenantId(tenantId);
            }
            userCenterProtectionOperations.saveBatch(enterprisesToSave, tenantId, command -> {
                if (!enterpriseRepository.saveBatch(enterprisesToSave)) {
                    throw new IllegalStateException("企业批量保存失败");
                }
                return Boolean.TRUE;
            });
        }

        if (CollectionUtils.isNotEmpty(qualificationsToSave)) {
            enterpriseQualificationRepository.saveOrUpdateBatch(qualificationsToSave);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @ProtectedOperation(ownerType = ProtectionOwnerType.Code.ENTERPRISE)
    public EnterpriseVO getByCode(String socialCreditCode) {
        Enterprise enterprise = enterpriseRepository.getBySocialCreditCode(socialCreditCode);
        return convertEnterpriseVo(enterprise);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean registerEnterprise(EnterpriseSaveDTO enterpriseSaveDto) {
        String socialCreditCode = enterpriseSaveDto.getSocialCreditCode();
        ArgumentAssert.notEmpty(socialCreditCode, "统一社会信用代码不能为空");
        Enterprise enterprise = enterpriseRepository.getBySocialCreditCode(socialCreditCode);
        if (enterprise == null) {
            enterprise = convertEnterpriseSaveModel(enterpriseSaveDto);
            return saveEnterpriseWithProtection(enterprise);
        } else {
            Enterprise updated = convertEnterpriseSaveModel(enterpriseSaveDto);
            updated.setId(enterprise.getId()).setTenantId(enterprise.getTenantId());
            return updateEnterpriseWithProtection(updated, Collections.emptySet());
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    @ProtectedOperation(ownerType = ProtectionOwnerType.Code.ENTERPRISE)
    public EnterpriseVO registerEnterpriseUser(EnterpriseUserRegisterDTO enterpriseUserRegisterDto) {
        EnterpriseSaveDTO enterpriseSaveDto = enterpriseUserRegisterDto.getEnterprise();
        String socialCreditCode = enterpriseSaveDto.getSocialCreditCode();
        ArgumentAssert.notEmpty(socialCreditCode, "统一社会信用代码不能为空");
        Enterprise enterprise = enterpriseRepository.getBySocialCreditCode(socialCreditCode);
        if (enterprise == null) {
            enterprise = convertEnterpriseSaveModel(enterpriseSaveDto);
            enterprise.setStatus(Boolean.TRUE);
            saveEnterpriseWithProtection(enterprise);
        } else {
            log.info("企业【{}】已存在，则不做更新操作", enterprise.getEnterpriseName());
        }
        Long userId = enterpriseUserRegisterDto.getUserId();
        ArgumentAssert.notNull(userId, "用户ID不能为空");
        userRoleRelationRepository.remove(new LambdaQueryWrapper<UserRoleRelation>()
                .eq(UserRoleRelation::getRelationType, RelationTypeEnum.ENTERPRISE.getCode())
                .eq(UserRoleRelation::getUserId, userId));

        UserRoleRelation userRoleRelation = new UserRoleRelation();
        userRoleRelation.setUserId(userId);
        userRoleRelation.setOrganizationId(0L);
        userRoleRelation.setRelationType(RelationTypeEnum.ENTERPRISE.getCode());
        userRoleRelation.setRelationId(socialCreditCode);
        userRoleRelationRepository.save(userRoleRelation);
        if (StringUtils.isNotEmpty(enterpriseUserRegisterDto.getUserName())) {
            User user = new User();
            user.setId(userId);
            user.setName(enterpriseUserRegisterDto.getUserName());
            user.setNickname(enterpriseUserRegisterDto.getUserName());
            userRepository.updateById(user);
        }
        return convertEnterpriseVo(enterprise);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @ProtectedOperation(ownerType = ProtectionOwnerType.Code.USER)
    public List<UserVO> enterpriseUserList(EnterpriseDTO enterpriseDto) {
        List<String> socialCreditCodeList = filterSocialCreditCodeList(enterpriseDto);
        if (CollectionUtils.isEmpty(socialCreditCodeList)) {
            return Collections.emptyList();
        }
        return org.apollo.oauth.administration.principal.application.convert.MembershipSnapshotConvert.INSTANCE.users(enterpriseMemberQuery.userListBySocialCreditCodeList(socialCreditCodeList));
    }

    private List<String> filterSocialCreditCodeList(EnterpriseDTO enterpriseDto) {
        List<Enterprise> enterpriseList = Lists.newArrayList();
        String socialCreditCode = enterpriseDto.getSocialCreditCode();
        if (StringUtils.isNotEmpty(socialCreditCode)) {
            enterpriseList = enterpriseRepository.list(new LambdaQueryWrapper<Enterprise>()
                    .eq(Enterprise::getSocialCreditCode, socialCreditCode));
        }
        if (StringUtils.isNotEmpty(enterpriseDto.getEnterpriseName())) {
            String enterpriseName = enterpriseDto.getEnterpriseName();
            enterpriseList = enterpriseRepository.list(new LambdaQueryWrapper<Enterprise>()
                    .like(Enterprise::getEnterpriseName, enterpriseName));
        }
        return enterpriseList.stream().map(Enterprise::getSocialCreditCode).distinct().collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean enterpriseCache() {
        return enterpriseRepository.enterpriseCache();
    }
}
