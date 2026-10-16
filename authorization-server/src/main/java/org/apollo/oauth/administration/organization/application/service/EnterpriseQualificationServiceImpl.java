package org.apollo.oauth.administration.organization.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.List;
import javax.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.organization.application.convert.EnterpriseQualificationConvert;
import org.apollo.oauth.administration.organization.application.model.EnterpriseQualificationDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseQualificationSaveDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseQualificationUpdateDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseQualificationVO;
import org.apollo.oauth.administration.organization.application.service.EnterpriseQualificationService;
import org.apollo.oauth.administration.organization.domain.repository.EnterpriseQualificationRepository;
import org.apollo.oauth.administration.organization.domain.repository.EnterpriseRepository;
import org.apollo.oauth.administration.organization.infrastructure.entity.Enterprise;
import org.apollo.oauth.administration.organization.infrastructure.entity.EnterpriseQualification;
import org.apollo.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 企业资质 服务实现类
 * </p>
 *
 * @author lxy
 * @since 2024-09-03
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EnterpriseQualificationServiceImpl implements EnterpriseQualificationService {

    private final EnterpriseQualificationRepository enterpriseQualificationRepository;

    private final EnterpriseRepository enterpriseRepository;

    /**
     * 分页条件查询
     *
     * @param enterpriseQualificationDto: 企业资质DTO对象
     * @param page:                       分页入参
     * @return Page<EnterpriseQualificationVO>
     * @author lxy
     * @since 2024-09-03
     */
    @Override
    public Page<EnterpriseQualificationVO> page(Page<EnterpriseQualification> page, EnterpriseQualificationDTO enterpriseQualificationDto) {
        queryPageCheck(enterpriseQualificationDto);
        EnterpriseQualification enterpriseQualification = convertPageQueryEnterpriseQualification(enterpriseQualificationDto);
        QueryWrapper<EnterpriseQualification> queryWrapper = new QueryWrapper<>(enterpriseQualification);
        buildPageQueryWrapper(enterpriseQualification, queryWrapper);
        Page<EnterpriseQualification> enterpriseQualificationPage = enterpriseQualificationRepository.page(page, queryWrapper);
        return enhancePageResult(convertEnterpriseQualificationVoPage(enterpriseQualificationPage));
    }

    /**
     * 分页条件检查
     *
     * @param enterpriseQualificationDto: 企业资质DTO对象
     * @author lxy
     * @since 2024-09-03
     */
    private void queryPageCheck(EnterpriseQualificationDTO enterpriseQualificationDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param enterpriseQualificationDto: 企业资质DTO对象
     * @return EnterpriseQualification
     * @author lxy
     * @since 2024-09-03
     */
    private EnterpriseQualification convertPageQueryEnterpriseQualification(EnterpriseQualificationDTO enterpriseQualificationDto) {
        return EnterpriseQualificationConvert.INSTANCE.convertEnterpriseQualification(enterpriseQualificationDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param enterpriseQualification: 企业资质
     * @param queryWrapper:            查询Wrapper
     * @author lxy
     * @since 2024-09-03
     */
    private void buildPageQueryWrapper(EnterpriseQualification enterpriseQualification, QueryWrapper<EnterpriseQualification> queryWrapper) {
        queryWrapper.lambda().orderByDesc(EnterpriseQualification::getCreatedAt);
    }

    /**
     * 分页,增强返回参数追加
     *
     * @param enterpriseQualificationVoPage: 分页显示VO
     * @return Page<EnterpriseQualification>
     * @author lxy
     * @since 2024-09-03
     */
    private Page<EnterpriseQualificationVO> enhancePageResult(Page<EnterpriseQualificationVO> enterpriseQualificationVoPage) {
        enterpriseQualificationVoPage.getRecords().forEach(enterpriseQualificationVO -> {
        });
        return enterpriseQualificationVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page: 分页显示VO
     * @return Page<EnterpriseQualification>
     * @author lxy
     * @since 2024-09-03
     */
    private Page<EnterpriseQualificationVO> convertEnterpriseQualificationVoPage(Page<EnterpriseQualification> page) {
        return EnterpriseQualificationConvert.INSTANCE.convertEnterpriseQualificationVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param enterpriseQualificationDto: 企业资质DTO对象
     * @return List<EnterpriseQualificationVO>
     * @author lxy
     * @since 2024-09-03
     */
    @Override
    public List<EnterpriseQualificationVO> list(EnterpriseQualificationDTO enterpriseQualificationDto) {
        return findList(enterpriseQualificationDto, false);
    }

    /** 普通管理展示列表，数据库最多返回500条；完整集合仍使用原list契约。 */
    @Override
    public List<EnterpriseQualificationVO> listForManagement(EnterpriseQualificationDTO enterpriseQualificationDto) {
        return findList(enterpriseQualificationDto, true);
    }

    private List<EnterpriseQualificationVO> findList(EnterpriseQualificationDTO enterpriseQualificationDto, boolean managementList) {
        queryListCheck(enterpriseQualificationDto);
        EnterpriseQualification enterpriseQualification = convertEnterpriseQualificationListQuery(enterpriseQualificationDto);
        QueryWrapper<EnterpriseQualification> queryWrapper = new QueryWrapper<>(enterpriseQualification);
        buildListQueryWrapper(enterpriseQualification, queryWrapper);
        if (CollectionUtils.isNotEmpty(enterpriseQualificationDto.getSocialCreditCodeList())) {
            queryWrapper.lambda().in(EnterpriseQualification::getSocialCreditCode, enterpriseQualificationDto.getSocialCreditCodeList());
        }

        if (managementList) {
            queryWrapper.last(QueryLimiter.listLimitSql());
        }
        List<EnterpriseQualification> enterpriseQualificationList = enterpriseQualificationRepository.list(queryWrapper);
        List<EnterpriseQualificationVO> enterpriseQualificationVoList = convertEnterpriseQualificationVoList(enterpriseQualificationList);
        return enhanceListResult(enterpriseQualificationVoList);
    }

    /**
     * 集合条件检查
     *
     * @param enterpriseQualificationDto: 企业资质DTO对象
     * @author lxy
     * @since 2024-09-03
     */
    private void queryListCheck(EnterpriseQualificationDTO enterpriseQualificationDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param enterpriseQualificationDto: 企业资质DTO对象
     * @return Page<EnterpriseQualification>
     * @author lxy
     * @since 2024-09-03
     */
    private EnterpriseQualification convertEnterpriseQualificationListQuery(EnterpriseQualificationDTO enterpriseQualificationDto) {
        return EnterpriseQualificationConvert.INSTANCE.convertEnterpriseQualification(enterpriseQualificationDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param enterpriseQualification: 企业资质
     * @param queryWrapper:            查询Wrapper
     * @author lxy
     * @since 2024-09-03
     */
    private void buildListQueryWrapper(EnterpriseQualification enterpriseQualification, QueryWrapper<EnterpriseQualification> queryWrapper) {
        queryWrapper.lambda().orderByDesc(EnterpriseQualification::getCreatedAt);
    }

    /**
     * 列表显示模型转换
     *
     * @param enterpriseQualificationList: 企业资质列表
     * @return List<EnterpriseQualificationVO>
     * @author lxy
     * @since 2024-09-03
     */
    public List<EnterpriseQualificationVO> convertEnterpriseQualificationVoList(List<EnterpriseQualification> enterpriseQualificationList) {
        return EnterpriseQualificationConvert.INSTANCE.convertEnterpriseQualificationVoList(enterpriseQualificationList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param enterpriseQualificationVoList: 企业资质VO列表
     * @return List<EnterpriseQualification>
     * @author lxy
     * @since 2024-09-03
     */
    private List<EnterpriseQualificationVO> enhanceListResult(List<EnterpriseQualificationVO> enterpriseQualificationVoList) {
        enterpriseQualificationVoList.forEach(enterpriseQualificationVO -> {
        });
        return enterpriseQualificationVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id: id
     * @return EnterpriseQualificationVO
     * @author lxy
     * @since 2024-09-03
     */
    @Override
    public EnterpriseQualificationVO getById(Long id) {
        EnterpriseQualification enterpriseQualification = enterpriseQualificationRepository.getById(id);
        EnterpriseQualificationVO enterpriseQualificationVo = convertEnterpriseQualificationVo(enterpriseQualification);
        return enhanceResult(enterpriseQualificationVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param enterpriseQualification: 企业资质
     * @return EnterpriseQualificationVO
     * @author lxy
     * @since 2024-09-03
     */
    private EnterpriseQualificationVO convertEnterpriseQualificationVo(EnterpriseQualification enterpriseQualification) {
        return EnterpriseQualificationConvert.INSTANCE.convertEnterpriseQualificationVo(enterpriseQualification);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param enterpriseQualificationVO: 企业资质VO
     * @return EnterpriseQualification
     * @author lxy
     * @since 2024-09-03
     */
    private EnterpriseQualificationVO enhanceResult(EnterpriseQualificationVO enterpriseQualificationVO) {
        return enterpriseQualificationVO;
    }

    /**
     * 新增企业资质
     *
     * @param enterpriseQualificationSaveDto 企业资质新增对象
     * @return boolean
     * @author lxy
     * @since 2024-09-03
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(EnterpriseQualificationSaveDTO enterpriseQualificationSaveDto) {
        saveCheck(enterpriseQualificationSaveDto);
        EnterpriseQualification enterpriseQualification = convertEnterpriseQualificationSaveModel(enterpriseQualificationSaveDto);
        if (StringUtils.isNotEmpty(enterpriseQualification.getSocialCreditCode()) && StringUtils.isEmpty(enterpriseQualification.getEnterpriseName())) {
            Enterprise enterprise = enterpriseRepository.getBySocialCreditCode(enterpriseQualification.getSocialCreditCode());
            enterpriseQualification.setEnterpriseName(enterprise.getEnterpriseName());
        }
        return enterpriseQualificationRepository.save(enterpriseQualification);
    }

    /**
     * 保存检查
     *
     * @param enterpriseQualificationSaveDto: 企业资质保存Dto
     * @author lxy
     * @since 2024-09-03
     */
    private void saveCheck(EnterpriseQualificationSaveDTO enterpriseQualificationSaveDto) {

    }

    /**
     * 新增模型转换
     *
     * @param enterpriseQualificationSaveDto: 企业资质保存Dto
     * @return EnterpriseQualification
     * @author lxy
     * @since 2024-09-03
     */
    private EnterpriseQualification convertEnterpriseQualificationSaveModel(EnterpriseQualificationSaveDTO enterpriseQualificationSaveDto) {
        return EnterpriseQualificationConvert.INSTANCE.convertEnterpriseQualification(enterpriseQualificationSaveDto);
    }

    /**
     * 修改企业资质
     *
     * @param enterpriseQualificationUpdateDto 企业资质修改Dto
     * @return boolean
     * @author lxy
     * @since 2024-09-03
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(EnterpriseQualificationUpdateDTO enterpriseQualificationUpdateDto) {
        updateCheck(enterpriseQualificationUpdateDto);
        EnterpriseQualification enterpriseQualification = convertUpdateEnterpriseQualificationModel(enterpriseQualificationUpdateDto);
        LambdaUpdateWrapper<EnterpriseQualification> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(enterpriseQualification, lambdaUpdateWrapper);
        return enterpriseQualificationRepository.update(enterpriseQualification, lambdaUpdateWrapper);
    }

    /**
     * 更新检查
     *
     * @param enterpriseQualificationUpdateDto: 企业资质更新对象
     * @author lxy
     * @since 2024-09-03
     */
    private void updateCheck(EnterpriseQualificationUpdateDTO enterpriseQualificationUpdateDto) {

    }

    /**
     * 构建修改条件
     *
     * @param enterpriseQualification: 企业资质
     * @param updateWrapper:           更新Wrapper
     * @author lxy
     * @since 2024-09-03
     */
    private void buildUpdateWrapper(EnterpriseQualification enterpriseQualification, LambdaUpdateWrapper<EnterpriseQualification> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(EnterpriseQualification::getId, enterpriseQualification.getId());
    }

    /**
     * 修改模型转换
     *
     * @param enterpriseQualificationUpdateDto: 企业资质更新对象
     * @return EnterpriseQualification
     * @author lxy
     * @since 2024-09-03
     */
    public EnterpriseQualification convertUpdateEnterpriseQualificationModel(EnterpriseQualificationUpdateDTO enterpriseQualificationUpdateDto) {
        ArgumentAssert.notNull(enterpriseQualificationUpdateDto.getId(), "ID不能为空");
        return EnterpriseQualificationConvert.INSTANCE.convertEnterpriseQualification(enterpriseQualificationUpdateDto);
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
        return enterpriseQualificationRepository.removeById(id);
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
     * @param enterpriseQualificationDto 企业资质导出DTO
     * @param response                   http response
     * @author lxy
     * @since 2024-09-03
     */
    @Override
    public void exportData(EnterpriseQualificationDTO enterpriseQualificationDto, HttpServletResponse response) {

    }
}
