package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import javax.servlet.http.HttpServletResponse;
import com.github.sparkzxl.oauth.administration.principal.application.model.PasswordSecurityDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PasswordSecuritySaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PasswordSecurityUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.PasswordSecurityVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.PasswordSecurity;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 密码安全配置 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-04-26
 */
public interface PasswordSecurityService {


    /**
     * 密码安全配置分页条件查询
     *
     * @param page                 分页入参
     * @param passwordSecurityDto 密码安全配置DTO分页查询对象
     * @return Page<PasswordSecurityVO>
     */
    Page<PasswordSecurityVO> page(Page<PasswordSecurity> page, PasswordSecurityDTO passwordSecurityDto);


    /**
     * 密码安全配置集合条件查询
     *
     * @param passwordSecurityDto 密码安全配置DTO查询对象
     * @return List<PasswordSecurityVO>
     */
    List<PasswordSecurityVO> list(PasswordSecurityDTO passwordSecurityDto);


    /**
     * 根据id查询密码安全配置
     *
     * @param id id
     * @return PasswordSecurityVO
     */
    PasswordSecurityVO getById(Long id);

    /**
     * 新增密码安全配置
     *
     * @param passwordSecuritySaveDto 密码安全配置新增DTO
     * @return boolean
     */
    boolean save(PasswordSecuritySaveDTO passwordSecuritySaveDto);


    /**
     * 修改密码安全配置
     *
     * @param passwordSecurityUpdateDto 密码安全配置修改DTO
     * @return boolean
     */
    boolean updateById(PasswordSecurityUpdateDTO passwordSecurityUpdateDto);


    /**
     * 根据id删除密码安全配置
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
     * @param passwordSecurityDto 密码安全配置导出DTO
     * @param response            http response
     */
    void exportData(PasswordSecurityDTO passwordSecurityDto, HttpServletResponse response);
}
