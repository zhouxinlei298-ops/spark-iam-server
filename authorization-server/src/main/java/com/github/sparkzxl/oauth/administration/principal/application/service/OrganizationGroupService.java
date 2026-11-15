package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import javax.servlet.http.HttpServletResponse;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationGroupDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationGroupSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationGroupUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationGroupVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.OrganizationGroup;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 组织类别 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-12-10
 */
public interface OrganizationGroupService {


    /**
     * 组织类别分页条件查询
     *
     * @param page                  分页入参
     * @param organizationGroupDto 组织类别DTO分页查询对象
     * @return Page<OrganizationGroupVO>
     */
    Page<OrganizationGroupVO> page(Page<OrganizationGroup> page, OrganizationGroupDTO organizationGroupDto);


    /**
     * 组织类别集合条件查询
     *
     * @param organizationGroupDto 组织类别DTO查询对象
     * @return List<OrganizationGroupVO>
     */
    List<OrganizationGroupVO> list(OrganizationGroupDTO organizationGroupDto);

    /**
     * 查询组织类别普通管理展示列表。
     *
     * @param organizationGroupDto 组织类别查询对象
     * @return 组织类别展示列表，最多返回 500 条主记录
     */
    List<OrganizationGroupVO> listForManagement(OrganizationGroupDTO organizationGroupDto);


    /**
     * 根据id查询组织类别
     *
     * @param id id
     * @return OrganizationGroupVO
     */
    OrganizationGroupVO getById(Long id);

    /**
     * 新增组织类别
     *
     * @param organizationGroupSaveDto 组织类别新增DTO
     * @return boolean
     */
    boolean save(OrganizationGroupSaveDTO organizationGroupSaveDto);


    /**
     * 修改组织类别
     *
     * @param organizationGroupUpdateDto 组织类别修改DTO
     * @return boolean
     */
    boolean updateById(OrganizationGroupUpdateDTO organizationGroupUpdateDto);


    /**
     * 根据id删除组织类别
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);


    /**
     * Excel导入
     *
     * @param multipartFile 文件
     * @return Integer
     */
    Integer importExcel(MultipartFile multipartFile);


    /**
     * Excel导出
     *
     * @param organizationGroupDto 组织类别导出DTO
     * @param response             http response
     */
    void exportData(OrganizationGroupDTO organizationGroupDto, HttpServletResponse response);
}
