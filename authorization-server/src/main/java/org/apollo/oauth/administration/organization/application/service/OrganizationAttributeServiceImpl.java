package org.apollo.oauth.administration.organization.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.Collections;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.organization.application.convert.OrganizationAttributeConvert;
import org.apollo.oauth.administration.organization.application.model.OrganizationAttributeDTO;
import org.apollo.oauth.administration.organization.application.model.OrganizationAttributeSaveDTO;
import org.apollo.oauth.administration.organization.application.model.OrganizationAttributeUpdateDTO;
import org.apollo.oauth.administration.organization.application.model.OrganizationAttributeVO;
import org.apollo.oauth.administration.organization.application.service.OrganizationAttributeService;
import org.apollo.oauth.administration.organization.application.service.OrganizationProtectedAttributeCoordinator;
import org.apollo.oauth.administration.organization.domain.repository.OrganizationAttributeRepository;
import org.apollo.oauth.administration.organization.domain.service.OrganizationProtectedAttributeReadMasker;
import org.apollo.oauth.administration.organization.infrastructure.entity.OrganizationAttribute;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 组织属性 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-29
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrganizationAttributeServiceImpl implements OrganizationAttributeService {

    private final OrganizationAttributeRepository organizationAttributeRepository;
    private final OrganizationProtectedAttributeCoordinator protectedAttributeCoordinator;
    private final OrganizationProtectedAttributeReadMasker protectedAttributeReadMasker;

    /**
     * 分页条件查询
     *
     * @param organizationAttributeDto: 组织属性DTO对象
     * @param page:                     分页入参
     * @return Page<OrganizationAttributeVO>
     * @author zhouxinlei
     * @since 2023-08-29
     */
    @Override
    public Page<OrganizationAttributeVO> page(Page<OrganizationAttribute> page, OrganizationAttributeDTO organizationAttributeDto) {
        queryPageCheck(organizationAttributeDto);
        OrganizationAttribute organizationAttribute = convertPageQueryOrganizationAttribute(organizationAttributeDto);
        QueryWrapper<OrganizationAttribute> queryWrapper = new QueryWrapper<>(organizationAttribute);
        buildPageQueryWrapper(organizationAttribute, queryWrapper);
        Page<OrganizationAttribute> organizationAttributePage = organizationAttributeRepository.page(page, queryWrapper);
        organizationAttributePage.setRecords(protectedAttributeReadMasker.mask(organizationAttributePage.getRecords()));
        return enhancePageResult(convertOrganizationAttributeVoPage(organizationAttributePage));
    }

    /**
     * 分页条件检查
     *
     * @param organizationAttributeDto: 组织属性DTO对象
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private void queryPageCheck(OrganizationAttributeDTO organizationAttributeDto) {
        rejectProtectedValueQuery(organizationAttributeDto);
    }

    /**
     * 分页查询模型转换
     *
     * @param organizationAttributeDto: 组织属性DTO对象
     * @return OrganizationAttribute
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private OrganizationAttribute convertPageQueryOrganizationAttribute(OrganizationAttributeDTO organizationAttributeDto) {
        return OrganizationAttributeConvert.INSTANCE.convertOrganizationAttribute(organizationAttributeDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param organizationAttribute: 组织属性
     * @param queryWrapper:          查询Wrapper
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private void buildPageQueryWrapper(OrganizationAttribute organizationAttribute, QueryWrapper<OrganizationAttribute> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param organizationAttributeVoPage: 分页显示VO
     * @return Page<OrganizationAttribute>
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private Page<OrganizationAttributeVO> enhancePageResult(Page<OrganizationAttributeVO> organizationAttributeVoPage) {
        organizationAttributeVoPage.getRecords().forEach(organizationAttributeVO -> {
        });
        return organizationAttributeVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page: 分页显示VO
     * @return Page<OrganizationAttribute>
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private Page<OrganizationAttributeVO> convertOrganizationAttributeVoPage(Page<OrganizationAttribute> page) {
        return OrganizationAttributeConvert.INSTANCE.convertOrganizationAttributeVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param organizationAttributeDto: 组织属性DTO对象
     * @return List<OrganizationAttributeVO>
     * @author zhouxinlei
     * @since 2023-08-29
     */
    @Override
    public List<OrganizationAttributeVO> list(OrganizationAttributeDTO organizationAttributeDto) {
        queryListCheck(organizationAttributeDto);
        OrganizationAttribute organizationAttribute = convertOrganizationAttributeListQuery(organizationAttributeDto);
        QueryWrapper<OrganizationAttribute> queryWrapper = new QueryWrapper<>(organizationAttribute);
        buildListQueryWrapper(organizationAttribute, queryWrapper);
        List<OrganizationAttribute> organizationAttributeList = organizationAttributeRepository.list(queryWrapper);
        organizationAttributeList = protectedAttributeReadMasker.mask(organizationAttributeList);
        List<OrganizationAttributeVO> organizationAttributeVoList = convertOrganizationAttributeVoList(organizationAttributeList);
        return enhanceListResult(organizationAttributeVoList);
    }

    /**
     * 集合条件检查
     *
     * @param organizationAttributeDto: 组织属性DTO对象
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private void queryListCheck(OrganizationAttributeDTO organizationAttributeDto) {
        rejectProtectedValueQuery(organizationAttributeDto);
    }

    /**
     * 直接属性接口不允许用 field_value 过滤受保护动态字段；调用方必须走扩展属性 EQ 查询，
     * 由保护索引服务生成 eq_idx 后查询投影。
     */
    private void rejectProtectedValueQuery(OrganizationAttributeDTO organizationAttributeDto) {
        if (organizationAttributeDto != null && StringUtils.isNotBlank(organizationAttributeDto.getFieldValue())
                && protectedAttributeCoordinator.isProtected(organizationAttributeDto.getFieldCode())) {
            throw new IllegalArgumentException(
                    "Protected organization attribute value filtering is not supported");
        }
    }

    /**
     * 列表查询模型转换
     *
     * @param organizationAttributeDto: 组织属性DTO对象
     * @return Page<OrganizationAttribute>
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private OrganizationAttribute convertOrganizationAttributeListQuery(OrganizationAttributeDTO organizationAttributeDto) {
        return OrganizationAttributeConvert.INSTANCE.convertOrganizationAttribute(organizationAttributeDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param organizationAttribute: 组织属性
     * @param queryWrapper:          查询Wrapper
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private void buildListQueryWrapper(OrganizationAttribute organizationAttribute, QueryWrapper<OrganizationAttribute> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param organizationAttributeList: 组织属性列表
     * @return List<OrganizationAttributeVO>
     * @author zhouxinlei
     * @since 2023-08-29
     */
    public List<OrganizationAttributeVO> convertOrganizationAttributeVoList(List<OrganizationAttribute> organizationAttributeList) {
        return OrganizationAttributeConvert.INSTANCE.convertOrganizationAttributeVoList(organizationAttributeList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param organizationAttributeVoList: 组织属性VO列表
     * @return List<OrganizationAttribute>
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private List<OrganizationAttributeVO> enhanceListResult(List<OrganizationAttributeVO> organizationAttributeVoList) {
        organizationAttributeVoList.forEach(organizationAttributeVO -> {
        });
        return organizationAttributeVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id: id
     * @return OrganizationAttributeVO
     * @author zhouxinlei
     * @since 2023-08-29
     */
    @Override
    public OrganizationAttributeVO getById(Long id) {
        OrganizationAttribute organizationAttribute = organizationAttributeRepository.getById(id);
        organizationAttribute = protectedAttributeReadMasker.mask(
                        organizationAttribute == null ? Collections.emptyList() : Collections.singletonList(organizationAttribute))
                .stream().findFirst().orElse(null);
        OrganizationAttributeVO organizationAttributeVo = convertOrganizationAttributeVo(organizationAttribute);
        return enhanceResult(organizationAttributeVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param organizationAttribute: 组织属性
     * @return OrganizationAttributeVO
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private OrganizationAttributeVO convertOrganizationAttributeVo(OrganizationAttribute organizationAttribute) {
        return OrganizationAttributeConvert.INSTANCE.convertOrganizationAttributeVo(organizationAttribute);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param organizationAttributeVO: 组织属性VO
     * @return OrganizationAttribute
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private OrganizationAttributeVO enhanceResult(OrganizationAttributeVO organizationAttributeVO) {
        return organizationAttributeVO;
    }

    /**
     * 新增组织属性
     *
     * @param organizationAttributeSaveDto 组织属性新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2023-08-29
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(OrganizationAttributeSaveDTO organizationAttributeSaveDto) {
        saveCheck(organizationAttributeSaveDto);
        OrganizationAttribute organizationAttribute = convertOrganizationAttributeSaveModel(organizationAttributeSaveDto);
        organizationAttribute = protectedAttributeCoordinator.prepareSave(organizationAttribute);
        boolean saved = organizationAttributeRepository.save(organizationAttribute);
        if (!saved && protectedAttributeCoordinator.isProtected(organizationAttribute.getFieldCode())) {
            throw new IllegalStateException("organization protected attribute business row was rejected");
        }
        return saved;
    }

    /**
     * 保存检查
     *
     * @param organizationAttributeSaveDto: 组织属性保存Dto
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private void saveCheck(OrganizationAttributeSaveDTO organizationAttributeSaveDto) {

    }

    /**
     * 新增模型转换
     *
     * @param organizationAttributeSaveDto: 组织属性保存Dto
     * @return OrganizationAttribute
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private OrganizationAttribute convertOrganizationAttributeSaveModel(OrganizationAttributeSaveDTO organizationAttributeSaveDto) {
        return OrganizationAttributeConvert.INSTANCE.convertOrganizationAttribute(organizationAttributeSaveDto);
    }

    /**
     * 修改组织属性
     *
     * @param organizationAttributeUpdateDto 组织属性修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2023-08-29
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(OrganizationAttributeUpdateDTO organizationAttributeUpdateDto) {
        updateCheck(organizationAttributeUpdateDto);
        OrganizationAttribute organizationAttribute = convertUpdateOrganizationAttributeModel(organizationAttributeUpdateDto);
        OrganizationProtectedAttributeCoordinator.DirectUpdate directUpdate =
                protectedAttributeCoordinator.prepareUpdate(organizationAttribute);
        organizationAttribute = directUpdate.getAttribute();
        LambdaUpdateWrapper<OrganizationAttribute> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(organizationAttribute, lambdaUpdateWrapper);
        if (directUpdate.isUpdateFieldValue() && organizationAttribute.getFieldValue() != null) {
            lambdaUpdateWrapper.set(OrganizationAttribute::getFieldValue, organizationAttribute.getFieldValue());
        }
        if (organizationAttribute.getOrganizationId() != null) {
            lambdaUpdateWrapper.set(OrganizationAttribute::getOrganizationId, organizationAttribute.getOrganizationId());
        }
        if (organizationAttribute.getFieldType() != null) {
            lambdaUpdateWrapper.set(OrganizationAttribute::getFieldType, organizationAttribute.getFieldType());
        }
        if (organizationAttribute.getFieldName() != null) {
            lambdaUpdateWrapper.set(OrganizationAttribute::getFieldName, organizationAttribute.getFieldName());
        }
        if (directUpdate.isProtectedUpdate() && directUpdate.getExpectedFieldValue() != null) {
            lambdaUpdateWrapper.eq(OrganizationAttribute::getFieldValue, directUpdate.getExpectedFieldValue());
        }
        boolean updated = organizationAttributeRepository.update(null, lambdaUpdateWrapper);
        if (!updated && directUpdate.isProtectedUpdate() && directUpdate.isUpdateFieldValue()) {
            throw new IllegalStateException("organization protected attribute business row was changed concurrently");
        }
        return updated;
    }

    /**
     * 更新检查
     *
     * @param organizationAttributeUpdateDto: 组织属性更新对象
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private void updateCheck(OrganizationAttributeUpdateDTO organizationAttributeUpdateDto) {

    }

    /**
     * 构建修改条件
     *
     * @param organizationAttribute: 组织属性
     * @param updateWrapper:         更新Wrapper
     * @author zhouxinlei
     * @since 2023-08-29
     */
    private void buildUpdateWrapper(OrganizationAttribute organizationAttribute, LambdaUpdateWrapper<OrganizationAttribute> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(OrganizationAttribute::getId, organizationAttribute.getId());
    }

    /**
     * 修改模型转换
     *
     * @param organizationAttributeUpdateDto: 组织属性更新对象
     * @return OrganizationAttribute
     * @author zhouxinlei
     * @since 2023-08-29
     */
    public OrganizationAttribute convertUpdateOrganizationAttributeModel(OrganizationAttributeUpdateDTO organizationAttributeUpdateDto) {
        ArgumentAssert.notNull(organizationAttributeUpdateDto.getId(), "ID不能为空");
        return OrganizationAttributeConvert.INSTANCE.convertOrganizationAttribute(organizationAttributeUpdateDto);
    }

    /**
     * 删除
     *
     * @param id: id
     * @return boolean
     * @author zhouxinlei
     * @since 2023-08-29
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        return protectedAttributeCoordinator.deleteAttribute(id);
    }
}
