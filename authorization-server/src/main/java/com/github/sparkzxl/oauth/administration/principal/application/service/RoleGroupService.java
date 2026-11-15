package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import javax.servlet.http.HttpServletResponse;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleGroupDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleGroupSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleGroupUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleGroupVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RoleGroup;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 角色组 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-12-16
 */
public interface RoleGroupService {

    /**
     * 角色组分页条件查询
     *
     * @param page          分页入参
     * @param roleGroupDto 角色组DTO分页查询对象
     * @return Page<RoleGroupVO>
     */
    Page<RoleGroupVO> page(Page<RoleGroup> page, RoleGroupDTO roleGroupDto);


    /**
     * 角色组集合条件查询
     *
     * @param roleGroupDto 角色组DTO查询对象
     * @return List<RoleGroupVO>
     */
    List<RoleGroupVO> list(RoleGroupDTO roleGroupDto);


    /**
     * 根据id查询角色组
     *
     * @param id id
     * @return RoleGroupVO
     */
    RoleGroupVO getById(Long id);

    /**
     * 新增角色组
     *
     * @param roleGroupSaveDto 角色组新增DTO
     * @return boolean
     */
    boolean save(RoleGroupSaveDTO roleGroupSaveDto);


    /**
     * 修改角色组
     *
     * @param roleGroupUpdateDto 角色组修改DTO
     * @return boolean
     */
    boolean updateById(RoleGroupUpdateDTO roleGroupUpdateDto);


    /**
     * 根据id删除角色组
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
     * @param roleGroupDto 角色组导出DTO
     * @param response     http response
     */
    void exportData(RoleGroupDTO roleGroupDto, HttpServletResponse response);
}
