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
import com.github.sparkzxl.oauth.administration.principal.application.convert.RoleGroupConvert;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleGroupDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleGroupSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleGroupUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleGroupVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.RoleGroupService;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.RoleGroupRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.RoleRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Role;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RoleGroup;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 角色组 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-12-16
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RoleGroupServiceImpl implements RoleGroupService {

    private final RoleGroupRepository roleGroupRepository;
    private final RoleRepository roleRepository;

    /**
     * 分页条件查询
     *
     * @param roleGroupDto 角色组DTO对象
     * @param page 分页入参
     * @return Page<RoleGroupVO>
     * @author zhouxinlei
     * @since 2024-12-16
     */
    @Override
    public Page<RoleGroupVO> page(Page<RoleGroup> page, RoleGroupDTO roleGroupDto) {
        queryPageCheck(roleGroupDto);
        RoleGroup roleGroup = convertPageQueryRoleGroup(roleGroupDto);
        QueryWrapper<RoleGroup> queryWrapper = new QueryWrapper<>(roleGroup);
        buildPageQueryWrapper(roleGroup, queryWrapper);
        Page<RoleGroup> roleGroupPage = roleGroupRepository.page(page, queryWrapper);
        return enhancePageResult(convertRoleGroupVoPage(roleGroupPage));
    }

    /**
     * 分页条件检查
     *
     * @param roleGroupDto 角色组DTO对象
     * @author zhouxinlei
     * @since 2024-12-16
     */
    private void queryPageCheck(RoleGroupDTO roleGroupDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param roleGroupDto 角色组DTO对象
     * @return RoleGroup
     * @author zhouxinlei
     * @since 2024-12-16
     */
    private RoleGroup convertPageQueryRoleGroup(RoleGroupDTO roleGroupDto) {
        return RoleGroupConvert.INSTANCE.convertRoleGroup(roleGroupDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param roleGroup 角色组
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2024-12-16
     */
    private void buildPageQueryWrapper(RoleGroup roleGroup, QueryWrapper<RoleGroup> queryWrapper) {
        queryWrapper.lambda().orderByAsc(RoleGroup::getSort);
    }

    /**
     * 分页,增强返回参数追加
     *
     * @param roleGroupVoPage 分页显示VO
     * @return Page<RoleGroup>
     * @author zhouxinlei
     * @since 2024-12-16
     */
    private Page<RoleGroupVO> enhancePageResult(Page<RoleGroupVO> roleGroupVoPage) {
        if (CollectionUtils.isNotEmpty(roleGroupVoPage.getRecords())) {
            List<String> codeList = roleGroupVoPage.getRecords().stream().map(RoleGroupVO::getCode).collect(Collectors.toList());
            List<Role> organizationList = roleRepository.list(new LambdaQueryWrapper<Role>().in(Role::getType, codeList));
            Map<String, Long> roleCountMap = organizationList.stream().collect(Collectors.groupingBy(Role::getType, Collectors.counting()));
            roleGroupVoPage.getRecords().forEach(roleGroupVo -> {
                Long count = roleCountMap.getOrDefault(roleGroupVo.getCode(), 0L);
                roleGroupVo.setCount(count.intValue());
            });
        }
        return roleGroupVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<RoleGroup>
     * @author zhouxinlei
     * @since 2024-12-16
     */
    private Page<RoleGroupVO> convertRoleGroupVoPage(Page<RoleGroup> page) {
        return RoleGroupConvert.INSTANCE.convertRoleGroupVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param roleGroupDto 角色组DTO对象
     * @return List<RoleGroupVO>
     * @author zhouxinlei
     * @since 2024-12-16
     */
    @Override
    public List<RoleGroupVO> list(RoleGroupDTO roleGroupDto) {
        queryListCheck(roleGroupDto);
        RoleGroup roleGroup = convertRoleGroupListQuery(roleGroupDto);
        QueryWrapper<RoleGroup> queryWrapper = new QueryWrapper<>(roleGroup);
        buildListQueryWrapper(roleGroup, queryWrapper);
        List<RoleGroup> roleGroupList = roleGroupRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<RoleGroupVO> roleGroupVoList = convertRoleGroupVoList(roleGroupList);
        return enhanceListResult(roleGroupVoList);
    }

    /**
     * 集合条件检查
     *
     * @param roleGroupDto 角色组DTO对象
     * @author zhouxinlei
     * @since 2024-12-16
     */
    private void queryListCheck(RoleGroupDTO roleGroupDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param roleGroupDto 角色组DTO对象
     * @return Page<RoleGroup>
     * @author zhouxinlei
     * @since 2024-12-16
     */
    private RoleGroup convertRoleGroupListQuery(RoleGroupDTO roleGroupDto) {
        return RoleGroupConvert.INSTANCE.convertRoleGroup(roleGroupDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param roleGroup 角色组
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2024-12-16
     */
    private void buildListQueryWrapper(RoleGroup roleGroup, QueryWrapper<RoleGroup> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param roleGroupList 角色组列表
     * @return List<RoleGroupVO>
     * @author zhouxinlei
     * @since 2024-12-16
     */
    public List<RoleGroupVO> convertRoleGroupVoList(List<RoleGroup> roleGroupList) {
        return RoleGroupConvert.INSTANCE.convertRoleGroupVoList(roleGroupList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param roleGroupVoList 角色组VO列表
     * @return List<RoleGroup>
     * @author zhouxinlei
     * @since 2024-12-16
     */
    private List<RoleGroupVO> enhanceListResult(List<RoleGroupVO> roleGroupVoList) {
        roleGroupVoList.forEach(roleGroupVo -> {
        });
        return roleGroupVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return RoleGroupVO
     * @author zhouxinlei
     * @since 2024-12-16
     */
    @Override
    public RoleGroupVO getById(Long id) {
        RoleGroup roleGroup = roleGroupRepository.getById(id);
        RoleGroupVO roleGroupVo = convertRoleGroupVo(roleGroup);
        return enhanceResult(roleGroupVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param roleGroup 角色组
     * @return RoleGroupVO
     * @author zhouxinlei
     * @since 2024-12-16
     */
    private RoleGroupVO convertRoleGroupVo(RoleGroup roleGroup) {
        return RoleGroupConvert.INSTANCE.convertRoleGroupVo(roleGroup);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param roleGroupVo 角色组VO
     * @return RoleGroup
     * @author zhouxinlei
     * @since 2024-12-16
     */
    private RoleGroupVO enhanceResult(RoleGroupVO roleGroupVo) {
        return roleGroupVo;
    }

    /**
     * 新增角色组
     *
     * @param roleGroupSaveDto 角色组新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2024-12-16
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(RoleGroupSaveDTO roleGroupSaveDto) {
        saveCheck(roleGroupSaveDto);
        RoleGroup roleGroup = convertRoleGroupSaveModel(roleGroupSaveDto);
        return roleGroupRepository.save(roleGroup);
    }

    /**
     * 保存检查
     *
     * @param roleGroupSaveDto 角色组保存Dto
     * @author zhouxinlei
     * @since 2024-12-16
     */
    private void saveCheck(RoleGroupSaveDTO roleGroupSaveDto) {
        String code = roleGroupSaveDto.getCode();
        long count = roleGroupRepository.count(new LambdaQueryWrapper<RoleGroup>().eq(RoleGroup::getCode, code));
        ArgumentAssert.isTrue(count == 0, "角色分组编码不能重复");
    }

    /**
     * 新增模型转换
     *
     * @param roleGroupSaveDto 角色组保存Dto
     * @return RoleGroup
     * @author zhouxinlei
     * @since 2024-12-16
     */
    private RoleGroup convertRoleGroupSaveModel(RoleGroupSaveDTO roleGroupSaveDto) {
        return RoleGroupConvert.INSTANCE.convertRoleGroup(roleGroupSaveDto);
    }

    /**
     * 修改角色组
     *
     * @param roleGroupUpdateDto 角色组修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2024-12-16
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(RoleGroupUpdateDTO roleGroupUpdateDto) {
        updateCheck(roleGroupUpdateDto);
        RoleGroup roleGroup = convertUpdateRoleGroupModel(roleGroupUpdateDto);
        LambdaUpdateWrapper<RoleGroup> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(roleGroup, lambdaUpdateWrapper);
        return roleGroupRepository.update(roleGroup, lambdaUpdateWrapper);
    }

    /**
     * 更新检查
     *
     * @param roleGroupUpdateDto 角色组更新对象
     * @author zhouxinlei
     * @since 2024-12-16
     */
    private void updateCheck(RoleGroupUpdateDTO roleGroupUpdateDto) {
        String code = roleGroupUpdateDto.getCode();
        long count = roleGroupRepository.count(new LambdaQueryWrapper<RoleGroup>()
                .eq(RoleGroup::getCode, code)
                .ne(RoleGroup::getId, roleGroupUpdateDto.getId()));
        ArgumentAssert.isTrue(count == 0, "角色分组编码不能重复");
    }

    /**
     * 构建修改条件
     *
     * @param roleGroup 角色组
     * @param updateWrapper 更新Wrapper
     * @author zhouxinlei
     * @since 2024-12-16
     */
    private void buildUpdateWrapper(RoleGroup roleGroup, LambdaUpdateWrapper<RoleGroup> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(RoleGroup::getId, roleGroup.getId());
    }

    /**
     * 修改模型转换
     *
     * @param roleGroupUpdateDto 角色组更新对象
     * @return RoleGroup
     * @author zhouxinlei
     * @since 2024-12-16
     */
    public RoleGroup convertUpdateRoleGroupModel(RoleGroupUpdateDTO roleGroupUpdateDto) {
        ArgumentAssert.notNull(roleGroupUpdateDto.getId(), "ID不能为空");
        return RoleGroupConvert.INSTANCE.convertRoleGroup(roleGroupUpdateDto);
    }

    /**
     * 删除
     *
     * @param id id
     * @return boolean
     * @author zhouxinlei
     * @since 2024-12-16
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        return roleGroupRepository.removeById(id);
    }

    /**
     * Excel导入
     *
     * @param multipartFile 文件
     * @return Integer
     * @author zhouxinlei
     * @since 2024-12-16
     */
    @Override
    public Integer importExcel(MultipartFile multipartFile) {
        return 0;
    }

    /**
     * Excel导出
     *
     * @param roleGroupDto 角色组导出DTO
     * @param response     http response
     * @author zhouxinlei
     * @since 2024-12-16
     */
    @Override
    public void exportData(RoleGroupDTO roleGroupDto, HttpServletResponse response) {

    }
}
