package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.mybatis.dto.DeleteDTO;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.application.model.ResourceDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.ResourceSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.ResourceUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.ResourceVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Resource;

/**
 * <p>
 * 资源信息 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
public interface ResourceService {


    /**
     * 资源信息分页条件查询
     *
     * @param page         分页入参
     * @param resourceDto 资源信息DTO分页查询对象
     * @return Page<ResourceVO>
     */
    Page<ResourceVO> page(Page<Resource> page, ResourceDTO resourceDto);


    /**
     * 资源信息集合条件查询
     *
     * @param resourceDto 资源信息DTO查询对象
     * @return List<ResourceVO>
     */
    List<ResourceVO> list(ResourceDTO resourceDto);


    /**
     * 根据id查询资源信息
     *
     * @param id id
     * @return ResourceVO
     */
    ResourceVO getById(Long id);

    /**
     * 新增资源信息
     *
     * @param resourceSaveDto 资源信息新增DTO
     * @return boolean
     */
    boolean save(ResourceSaveDTO resourceSaveDto);


    /**
     * 修改资源信息
     *
     * @param resourceUpdateDto 资源信息修改DTO
     * @return boolean
     */
    boolean updateById(ResourceUpdateDTO resourceUpdateDto);


    /**
     * 根据id删除资源信息
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);

    /**
     * 批量删除
     *
     * @param deleteDto 删除入参
     * @return boolean
     */
    boolean deleteBatchByIds(DeleteDTO<Long> deleteDto);

}
