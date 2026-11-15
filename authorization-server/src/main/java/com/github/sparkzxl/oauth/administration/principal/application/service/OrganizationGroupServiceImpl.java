package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javax.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import com.github.sparkzxl.oauth.administration.principal.application.convert.OrganizationGroupConvert;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationGroupDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationGroupSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationGroupUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationGroupVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.OrganizationGroupService;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.OrganizationGroupRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.OrganizationRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Organization;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.OrganizationGroup;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 组织类别 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-12-10
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrganizationGroupServiceImpl implements OrganizationGroupService {

    private final OrganizationGroupRepository organizationGroupRepository;
    private final PrincipalDefaultsService principalDefaultsService;
    private final OrganizationRepository organizationRepository;

    /**
     * 分页条件查询
     *
     * @param organizationGroupDto 组织类别DTO对象
     * @param page 分页入参
     * @return Page<OrganizationGroupVO>
     * @author zhouxinlei
     * @since 2024-12-10
     */
    @Override
    public Page<OrganizationGroupVO> page(Page<OrganizationGroup> page, OrganizationGroupDTO organizationGroupDto) {
        queryPageCheck(organizationGroupDto);
        OrganizationGroup organizationGroup = convertPageQueryOrganizationGroup(organizationGroupDto);
        QueryWrapper<OrganizationGroup> queryWrapper = new QueryWrapper<>(organizationGroup);
        buildPageQueryWrapper(organizationGroup, queryWrapper);
        Page<OrganizationGroup> organizationGroupPage = organizationGroupRepository.page(page, queryWrapper);
        return enhancePageResult(convertOrganizationGroupVoPage(organizationGroupPage));
    }

    /**
     * 分页条件检查
     *
     * @param organizationGroupDto 组织类别DTO对象
     * @author zhouxinlei
     * @since 2024-12-10
     */
    private void queryPageCheck(OrganizationGroupDTO organizationGroupDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param organizationGroupDto 组织类别DTO对象
     * @return OrganizationGroup
     * @author zhouxinlei
     * @since 2024-12-10
     */
    private OrganizationGroup convertPageQueryOrganizationGroup(OrganizationGroupDTO organizationGroupDto) {
        return OrganizationGroupConvert.INSTANCE.convertOrganizationGroup(organizationGroupDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param organizationGroup 组织类别
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2024-12-10
     */
    private void buildPageQueryWrapper(OrganizationGroup organizationGroup, QueryWrapper<OrganizationGroup> queryWrapper) {
        queryWrapper.lambda().orderByAsc(OrganizationGroup::getSort);
    }

    /**
     * 分页,增强返回参数追加
     *
     * @param organizationGroupVoPage 分页显示VO
     * @return Page<OrganizationGroup>
     * @author zhouxinlei
     * @since 2024-12-10
     */
    private Page<OrganizationGroupVO> enhancePageResult(Page<OrganizationGroupVO> organizationGroupVoPage) {
        if (CollectionUtils.isNotEmpty(organizationGroupVoPage.getRecords())) {
            List<String> codeList = organizationGroupVoPage.getRecords().stream().map(OrganizationGroupVO::getCode).collect(Collectors.toList());
            List<Organization> organizationList = organizationRepository.list(new LambdaQueryWrapper<Organization>().in(Organization::getOrganizationType, codeList));
            Map<String, Long> organizationCountMap = organizationList.stream().collect(Collectors.groupingBy(Organization::getOrganizationType, Collectors.counting()));
            organizationGroupVoPage.getRecords().forEach(organizationGroupVo -> {
                Long count = organizationCountMap.getOrDefault(organizationGroupVo.getCode(), 0L);
                organizationGroupVo.setCount(count.intValue());
            });
        }
        return organizationGroupVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<OrganizationGroup>
     * @author zhouxinlei
     * @since 2024-12-10
     */
    private Page<OrganizationGroupVO> convertOrganizationGroupVoPage(Page<OrganizationGroup> page) {
        return OrganizationGroupConvert.INSTANCE.convertOrganizationGroupVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param organizationGroupDto 组织类别DTO对象
     * @return List<OrganizationGroupVO>
     * @author zhouxinlei
     * @since 2024-12-10
     */
    @Override
    public List<OrganizationGroupVO> list(OrganizationGroupDTO organizationGroupDto) {
        return findList(organizationGroupDto, false);
    }

    /** 普通管理展示列表，数据库最多返回500条；完整集合仍使用原list契约。 */
    @Override
    public List<OrganizationGroupVO> listForManagement(OrganizationGroupDTO organizationGroupDto) {
        // 管理端数据源始终确保默认主体数据存在，避免空租户下拉无选项
        principalDefaultsService.ensureDefaults();
        return findList(organizationGroupDto, true);
    }

    private List<OrganizationGroupVO> findList(OrganizationGroupDTO organizationGroupDto, boolean managementList) {
        queryListCheck(organizationGroupDto);
        OrganizationGroup organizationGroup = convertOrganizationGroupListQuery(organizationGroupDto);
        QueryWrapper<OrganizationGroup> queryWrapper = new QueryWrapper<>(organizationGroup);
        buildListQueryWrapper(organizationGroup, queryWrapper);
        queryWrapper.lambda().notIn(CollectionUtils.isNotEmpty(organizationGroupDto.getExcludeCodeList()),
                OrganizationGroup::getCode, organizationGroupDto.getExcludeCodeList());
        if (managementList) {
            queryWrapper.last(QueryLimiter.listLimitSql());
        }
        List<OrganizationGroup> organizationGroupList = organizationGroupRepository.list(queryWrapper);
        List<OrganizationGroupVO> organizationGroupVoList = convertOrganizationGroupVoList(organizationGroupList);
        return enhanceListResult(organizationGroupVoList);
    }

    /**
     * 集合条件检查
     *
     * @param organizationGroupDto 组织类别DTO对象
     * @author zhouxinlei
     * @since 2024-12-10
     */
    private void queryListCheck(OrganizationGroupDTO organizationGroupDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param organizationGroupDto 组织类别DTO对象
     * @return Page<OrganizationGroup>
     * @author zhouxinlei
     * @since 2024-12-10
     */
    private OrganizationGroup convertOrganizationGroupListQuery(OrganizationGroupDTO organizationGroupDto) {
        return OrganizationGroupConvert.INSTANCE.convertOrganizationGroup(organizationGroupDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param organizationGroup 组织类别
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2024-12-10
     */
    private void buildListQueryWrapper(OrganizationGroup organizationGroup, QueryWrapper<OrganizationGroup> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param organizationGroupList 组织类别列表
     * @return List<OrganizationGroupVO>
     * @author zhouxinlei
     * @since 2024-12-10
     */
    public List<OrganizationGroupVO> convertOrganizationGroupVoList(List<OrganizationGroup> organizationGroupList) {
        return OrganizationGroupConvert.INSTANCE.convertOrganizationGroupVoList(organizationGroupList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param organizationGroupVoList 组织类别VO列表
     * @return List<OrganizationGroup>
     * @author zhouxinlei
     * @since 2024-12-10
     */
    private List<OrganizationGroupVO> enhanceListResult(List<OrganizationGroupVO> organizationGroupVoList) {
        return organizationGroupVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return OrganizationGroupVO
     * @author zhouxinlei
     * @since 2024-12-10
     */
    @Override
    public OrganizationGroupVO getById(Long id) {
        OrganizationGroup organizationGroup = organizationGroupRepository.getById(id);
        OrganizationGroupVO organizationGroupVo = convertOrganizationGroupVo(organizationGroup);
        return enhanceResult(organizationGroupVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param organizationGroup 组织类别
     * @return OrganizationGroupVO
     * @author zhouxinlei
     * @since 2024-12-10
     */
    private OrganizationGroupVO convertOrganizationGroupVo(OrganizationGroup organizationGroup) {
        return OrganizationGroupConvert.INSTANCE.convertOrganizationGroupVo(organizationGroup);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param organizationGroupVO 组织类别VO
     * @return OrganizationGroup
     * @author zhouxinlei
     * @since 2024-12-10
     */
    private OrganizationGroupVO enhanceResult(OrganizationGroupVO organizationGroupVO) {
        return organizationGroupVO;
    }

    /**
     * 新增组织类别
     *
     * @param organizationGroupSaveDto 组织类别新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2024-12-10
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(OrganizationGroupSaveDTO organizationGroupSaveDto) {
        saveCheck(organizationGroupSaveDto);
        OrganizationGroup organizationGroup = convertOrganizationGroupSaveModel(organizationGroupSaveDto);
        return organizationGroupRepository.save(organizationGroup);
    }

    /**
     * 保存检查
     *
     * @param organizationGroupSaveDto 组织类别保存Dto
     * @author zhouxinlei
     * @since 2024-12-10
     */
    private void saveCheck(OrganizationGroupSaveDTO organizationGroupSaveDto) {
        String code = organizationGroupSaveDto.getCode();
        long count = organizationGroupRepository.count(new LambdaQueryWrapper<OrganizationGroup>().eq(OrganizationGroup::getCode, code));
        ArgumentAssert.isTrue(count == 0, "组织类别编码不能重复");
    }

    /**
     * 新增模型转换
     *
     * @param organizationGroupSaveDto 组织类别保存Dto
     * @return OrganizationGroup
     * @author zhouxinlei
     * @since 2024-12-10
     */
    private OrganizationGroup convertOrganizationGroupSaveModel(OrganizationGroupSaveDTO organizationGroupSaveDto) {
        return OrganizationGroupConvert.INSTANCE.convertOrganizationGroup(organizationGroupSaveDto);
    }

    /**
     * 修改组织类别
     *
     * @param organizationGroupUpdateDto 组织类别修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2024-12-10
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(OrganizationGroupUpdateDTO organizationGroupUpdateDto) {
        updateCheck(organizationGroupUpdateDto);
        OrganizationGroup organizationGroup = convertUpdateOrganizationGroupModel(organizationGroupUpdateDto);
        LambdaUpdateWrapper<OrganizationGroup> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(organizationGroup, lambdaUpdateWrapper);
        return organizationGroupRepository.update(organizationGroup, lambdaUpdateWrapper);
    }

    /**
     * 更新检查
     *
     * @param organizationGroupUpdateDto 组织类别更新对象
     * @author zhouxinlei
     * @since 2024-12-10
     */
    private void updateCheck(OrganizationGroupUpdateDTO organizationGroupUpdateDto) {
        String code = organizationGroupUpdateDto.getCode();
        long count = organizationGroupRepository.count(new LambdaQueryWrapper<OrganizationGroup>()
                .eq(OrganizationGroup::getCode, code)
                .ne(OrganizationGroup::getId, organizationGroupUpdateDto.getId()));
        ArgumentAssert.isTrue(count == 0, "组织类别编码不能重复");
    }

    /**
     * 构建修改条件
     *
     * @param organizationGroup 组织类别
     * @param updateWrapper 更新Wrapper
     * @author zhouxinlei
     * @since 2024-12-10
     */
    private void buildUpdateWrapper(OrganizationGroup organizationGroup, LambdaUpdateWrapper<OrganizationGroup> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(OrganizationGroup::getId, organizationGroup.getId());
    }

    /**
     * 修改模型转换
     *
     * @param organizationGroupUpdateDto 组织类别更新对象
     * @return OrganizationGroup
     * @author zhouxinlei
     * @since 2024-12-10
     */
    public OrganizationGroup convertUpdateOrganizationGroupModel(OrganizationGroupUpdateDTO organizationGroupUpdateDto) {
        ArgumentAssert.notNull(organizationGroupUpdateDto.getId(), "ID不能为空");
        return OrganizationGroupConvert.INSTANCE.convertOrganizationGroup(organizationGroupUpdateDto);
    }

    /**
     * 删除
     *
     * @param id id
     * @return boolean
     * @author zhouxinlei
     * @since 2024-12-10
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        OrganizationGroup organizationGroup = organizationGroupRepository.getById(id);
        ArgumentAssert.notNull(organizationGroup, "组织类别为空");
        organizationRepository.deleteByOrganizationType(organizationGroup.getCode());
        return organizationGroupRepository.removeById(id);
    }

    /**
     * Excel导入
     *
     * @param multipartFile 文件
     * @return Integer
     * @author zhouxinlei
     * @since 2024-12-10
     */
    @Override
    public Integer importExcel(MultipartFile multipartFile) {
        return 0;
    }

    /**
     * Excel导出
     *
     * @param organizationGroupDto 组织类别导出DTO
     * @param response             http response
     * @author zhouxinlei
     * @since 2024-12-10
     */
    @Override
    public void exportData(OrganizationGroupDTO organizationGroupDto, HttpServletResponse response) {

    }
}
