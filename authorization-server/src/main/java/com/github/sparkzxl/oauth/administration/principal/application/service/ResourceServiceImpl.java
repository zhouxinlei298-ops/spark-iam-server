package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.mybatis.dto.DeleteDTO;
import com.google.common.collect.Lists;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import com.github.sparkzxl.oauth.administration.principal.application.convert.ResourceConvert;
import com.github.sparkzxl.oauth.administration.principal.application.model.ResourceDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.ResourceSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.ResourceUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.ResourceVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.ResourceService;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.ResourceRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Resource;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.ResourceTypeEnum;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 资源信息 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ResourceServiceImpl implements ResourceService {

    private final ResourceRepository resourceRepository;

    /**
     * {@inheritDoc}
     */
    @Override
    public Page<ResourceVO> page(Page<Resource> page, ResourceDTO resourceDto) {
        queryPageCheck(resourceDto);
        Resource resource = convertPageQueryResource(resourceDto);
        QueryWrapper<Resource> queryWrapper = new QueryWrapper<>(resource);
        buildPageQueryWrapper(resource, queryWrapper);
        Page<Resource> resourcePage = resourceRepository.page(page, queryWrapper);
        return enhancePageResult(convertResourceVoPage(resourcePage));
    }

    /**
     * 分页条件检查
     *
     * @param resourceDto 资源信息DTO对象
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void queryPageCheck(ResourceDTO resourceDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param resourceDto 资源信息DTO对象
     * @return Resource
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Resource convertPageQueryResource(ResourceDTO resourceDto) {
        return ResourceConvert.INSTANCE.convertResource(resourceDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param resource 资源信息
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void buildPageQueryWrapper(Resource resource, QueryWrapper<Resource> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param resourceVoPage 分页显示VO
     * @return Page<Resource>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Page<ResourceVO> enhancePageResult(Page<ResourceVO> resourceVoPage) {
        resourceVoPage.getRecords().forEach(resourceVo -> {
            String type = resourceVo.getType();
            String desc = ResourceTypeEnum.getDesc(type);
            resourceVo.setTypeName(desc);
        });
        return resourceVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<Resource>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Page<ResourceVO> convertResourceVoPage(Page<Resource> page) {
        return ResourceConvert.INSTANCE.convertResourceVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param resourceDto 资源信息DTO对象
     * @return List<ResourceVO>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    public List<ResourceVO> list(ResourceDTO resourceDto) {
        queryListCheck(resourceDto);
        Resource resource = convertResourceListQuery(resourceDto);
        QueryWrapper<Resource> queryWrapper = new QueryWrapper<>(resource);
        buildListQueryWrapper(resource, queryWrapper);
        queryWrapper.lambda().in(CollectionUtils.isNotEmpty(resourceDto.getMenuIdList()), Resource::getMenuId, resourceDto.getMenuIdList());
        List<Resource> resourceList = resourceRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<ResourceVO> resourceVoList = convertResourceVoList(resourceList);
        return enhanceListResult(resourceVoList);
    }

    /**
     * 集合条件检查
     *
     * @param resourceDto 资源信息DTO对象
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void queryListCheck(ResourceDTO resourceDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param resourceDto 资源信息DTO对象
     * @return Page<Resource>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Resource convertResourceListQuery(ResourceDTO resourceDto) {
        return ResourceConvert.INSTANCE.convertResource(resourceDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param resource 资源信息
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void buildListQueryWrapper(Resource resource, QueryWrapper<Resource> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param resourceList 资源信息列表
     * @return List<ResourceVO>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    public List<ResourceVO> convertResourceVoList(List<Resource> resourceList) {
        return ResourceConvert.INSTANCE.convertResourceVoList(resourceList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param resourceVoList 资源信息VO列表
     * @return List<Resource>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private List<ResourceVO> enhanceListResult(List<ResourceVO> resourceVoList) {
        resourceVoList.forEach(resourceVo -> {
            String type = resourceVo.getType();
            String desc = ResourceTypeEnum.getDesc(type);
            resourceVo.setTypeName(desc);
        });
        return resourceVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return ResourceVO
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    public ResourceVO getById(Long id) {
        Resource resource = resourceRepository.getById(id);
        ResourceVO resourceVo = convertResourceVo(resource);
        return enhanceResult(resourceVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param resource 资源信息
     * @return ResourceVO
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private ResourceVO convertResourceVo(Resource resource) {
        return ResourceConvert.INSTANCE.convertResourceVo(resource);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param resourceVo 资源信息VO
     * @return Resource
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private ResourceVO enhanceResult(ResourceVO resourceVo) {
        return resourceVo;
    }

    /**
     * 新增资源信息
     *
     * @param resourceSaveDto 资源信息新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(ResourceSaveDTO resourceSaveDto) {
        saveCheck(resourceSaveDto);
        Resource resource = convertResourceSaveModel(resourceSaveDto);
        return resourceRepository.save(resource);
    }

    /**
     * 保存检查
     *
     * @param resourceSaveDto 资源信息保存Dto
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void saveCheck(ResourceSaveDTO resourceSaveDto) {

    }

    /**
     * 新增模型转换
     *
     * @param resourceSaveDto 资源信息保存Dto
     * @return Resource
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Resource convertResourceSaveModel(ResourceSaveDTO resourceSaveDto) {
        return ResourceConvert.INSTANCE.convertResource(resourceSaveDto);
    }

    /**
     * 修改资源信息
     *
     * @param resourceUpdateDto 资源信息修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(ResourceUpdateDTO resourceUpdateDto) {
        updateCheck(resourceUpdateDto);
        Resource resource = convertUpdateResourceModel(resourceUpdateDto);
        LambdaUpdateWrapper<Resource> lambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        buildUpdateWrapper(resource, lambdaUpdateWrapper);
        return resourceRepository.update(resource, lambdaUpdateWrapper);
    }

    /**
     * 更新检查
     *
     * @param resourceUpdateDto 资源信息更新对象
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void updateCheck(ResourceUpdateDTO resourceUpdateDto) {

    }

    /**
     * 构建修改条件
     *
     * @param resource 资源信息
     * @param updateWrapper 更新Wrapper
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void buildUpdateWrapper(Resource resource, LambdaUpdateWrapper<Resource> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(Resource::getId, resource.getId());
    }

    /**
     * 修改模型转换
     *
     * @param resourceUpdateDto 资源信息更新对象
     * @return Resource
     * @author zhouxinlei
     * @since 2022-12-06
     */
    public Resource convertUpdateResourceModel(ResourceUpdateDTO resourceUpdateDto) {
        ArgumentAssert.notNull(resourceUpdateDto.getId(), "ID不能为空");
        return ResourceConvert.INSTANCE.convertResource(resourceUpdateDto);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        return resourceRepository.deleteByIdList(Lists.newArrayList(id));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteBatchByIds(DeleteDTO<Long> deleteDto) {
        List<Long> resourceIds = deleteDto.getIds();
        ArgumentAssert.notNull(resourceIds, "id集合不能为空");
        return resourceRepository.deleteByIdList(resourceIds);
    }
}
