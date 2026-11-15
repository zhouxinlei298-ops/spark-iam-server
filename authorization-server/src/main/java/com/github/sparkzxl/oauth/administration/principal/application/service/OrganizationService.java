package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.mybatis.dto.DeleteDTO;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserVO;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationTree;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Organization;

/**
 * <p>
 * 组织 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
public interface OrganizationService {

    /**
     * 组织分页条件查询
     *
     * @param page             分页入参
     * @param organizationDto 组织DTO分页查询对象
     * @return Page<OrganizationVO>
     */
    Page<OrganizationVO> page(Page<Organization> page, OrganizationDTO organizationDto);

    /**
     * 组织集合条件查询
     *
     * @param organizationDto 组织DTO查询对象
     * @return List<OrganizationVO>
     */
    List<OrganizationVO> list(OrganizationDTO organizationDto);

    /**
     * 查询组织普通管理展示列表。
     *
     * @param organizationDto 组织查询对象
     * @return 组织展示列表，最多返回 500 条主记录
     */
    List<OrganizationVO> listForManagement(OrganizationDTO organizationDto);

    /**
     * 根据id查询组织
     *
     * @param id id
     * @return OrganizationVO
     */
    OrganizationVO getById(Long id);

    /**
     * 新增组织
     *
     * @param organizationSaveDto 组织新增DTO
     * @return Long
     */
    Long save(OrganizationSaveDTO organizationSaveDto);

    /**
     * 修改组织
     *
     * @param organizationUpdateDto 组织修改DTO
     * @return Long
     */
    Long updateById(OrganizationUpdateDTO organizationUpdateDto);

    /**
     * 根据id删除组织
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

    /**
     * 查询组织tree列表
     *
     * @param organizationDto 组织DTO对象
     * @return List<OrganizationTree>
     */
    List<OrganizationTree> findOrganizationTree(OrganizationDTO organizationDto);

    /**
     * 全量组织
     *
     * @param organizationType 组织类型
     * @return List<OrganizationTree>
     */
    List<OrganizationTree> findOrganizationFullTree(String organizationType);

    /**
     * 统计
     *
     * @param organizationDto 组织DTO对象
     * @return Long
     */
    Long count(OrganizationDTO organizationDto);

    /**
     * 根据参数查询组织详情
     *
     * @param organizationDto 组织DTO对象
     * @return OrganizationVO
     */
    OrganizationVO getByParam(OrganizationDTO organizationDto);

    /**
     * 组织列递归表查询
     *
     * @param organizationDto 组织DTO对象
     * @return List<OrganizationVO>
     */
    List<OrganizationVO> organizationRecursiveList(OrganizationDTO organizationDto);

    /**
     * 获取组织ID及其所有父级组织ID（包含0）
     *
     * @param id 组织ID
     * @return List<Long>
     */
    List<Long> findAllParentIdListWithZero(Long id);
}
