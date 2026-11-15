package com.github.sparkzxl.oauth.administration.principal.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.util.List;
import java.util.Map;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Resource;

/**
 * <p>
 * 资源信息 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
public interface ResourceRepository extends IService<Resource> {

    /**
     * 根据菜单ID列表查询资源列表，并根据菜单ID进行分组
     *
     * @param menuIdList 菜单ID列表
     * @return Map<Long, List < Resource>>
     */
    Map<Long, List<Resource>> listMapByMenuIds(List<Long> menuIdList);

    /**
     * 根据资源id查询资源Map，并根据资源类型分组
     *
     * @param idList 资源ID集合
     * @return Map<String, List < Resource>>
     */
    Map<String, List<Resource>> listMapByIds(List<Long> idList);

    /**
     * 根据资源ID集合删除资源
     *
     * @param idList 资源ID集合
     * @return boolean
     */
    boolean deleteByIdList(List<Long> idList);

}
