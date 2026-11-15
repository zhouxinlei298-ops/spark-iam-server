package com.github.sparkzxl.oauth.administration.principal.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.application.model.ResourceDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.ResourceSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.ResourceUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.ResourceVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Resource;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 资源信息 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Mapper
public interface ResourceConvert {

    ResourceConvert INSTANCE = Mappers.getMapper(ResourceConvert.class);

    /**
     * resourceDto转换为Resource
     *
     * @param resourceDto 资源信息DTO对象
     * @return Resource
     */
    Resource convertResource(ResourceDTO resourceDto);

    /**
     * resourceSaveDto转换为Resource
     *
     * @param resourceSaveDto 资源信息保存对象
     * @return Resource
     */
    Resource convertResource(ResourceSaveDTO resourceSaveDto);

    /**
     * resourceUpdateDto转换为Resource
     *
     * @param resourceUpdateDto 资源信息更新对象
     * @return Resource
     */
    Resource convertResource(ResourceUpdateDTO resourceUpdateDto);

    /**
     * Resource转换为ResourceVO
     *
     * @param resource 资源信息DTO对象
     * @return ResourceVO
     */
    ResourceVO convertResourceVo(Resource resource);

    /**
     * resource列表转换为ResourceVO列表
     *
     * @param resourceList 资源信息列表
     * @return List<ResourceVO>
     */
    List<ResourceVO> convertResourceVoList(List<Resource> resourceList);

    /**
     * 资源信息分页对象转换为ResourceVO分页对象
     *
     * @param page 资源信息分页对象
     * @return Page<ResourceVO>
     */
    Page<ResourceVO> convertResourceVoPage(Page<Resource> page);
}
