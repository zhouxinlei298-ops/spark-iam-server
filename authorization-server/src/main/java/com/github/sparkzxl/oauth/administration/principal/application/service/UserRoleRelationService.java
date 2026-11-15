package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import javax.servlet.http.HttpServletResponse;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserRoleRelationDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserRoleRelationSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserRoleRelationUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserRoleRelationVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.UserRoleRelation;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 用户角色关联表 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-01-06 16:38:04
 */
public interface UserRoleRelationService {


    /**
     * 用户角色关联表分页条件查询
     *
     * @param page                 分页入参
     * @param userRoleRelationDto 用户角色关联表DTO分页查询对象
     * @return Page<UserRoleRelationVO>
     */
    Page<UserRoleRelationVO> page(Page<UserRoleRelation> page, UserRoleRelationDTO userRoleRelationDto);


    /**
     * 用户角色关联表集合条件查询
     *
     * @param userRoleRelationDto 用户角色关联表DTO查询对象
     * @return List<UserRoleRelationVO>
     */
    List<UserRoleRelationVO> list(UserRoleRelationDTO userRoleRelationDto);


    /**
     * 根据id查询用户角色关联表
     *
     * @param id id
     * @return UserRoleRelationVO
     */
    UserRoleRelationVO getById(Long id);

    /**
     * 新增用户角色关联表
     *
     * @param userRoleRelationSaveDto 用户角色关联表新增DTO
     * @return boolean
     */
    boolean save(UserRoleRelationSaveDTO userRoleRelationSaveDto);


    /**
     * 修改用户角色关联表
     *
     * @param userRoleRelationUpdateDto 用户角色关联表修改DTO
     * @return boolean
     */
    boolean updateById(UserRoleRelationUpdateDTO userRoleRelationUpdateDto);


    /**
     * 根据id删除用户角色关联表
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
     * @param userRoleRelationDto 用户角色关联表导出DTO
     * @param response            http response
     */
    void exportData(UserRoleRelationDTO userRoleRelationDto, HttpServletResponse response);
}
