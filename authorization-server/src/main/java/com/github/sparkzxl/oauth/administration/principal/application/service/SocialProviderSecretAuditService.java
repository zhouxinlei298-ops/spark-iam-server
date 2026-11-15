package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import javax.servlet.http.HttpServletResponse;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderSecretAuditDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderSecretAuditSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderSecretAuditUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderSecretAuditVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.SocialProviderSecretAudit;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 社交供应商密钥审计 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-18 18:52:37
 */
public interface SocialProviderSecretAuditService {


    /**
     * 社交供应商密钥审计分页条件查询
     *
     * @param page                          分页入参
     * @param socialProviderSecretAuditDto 社交供应商密钥审计DTO分页查询对象
     * @return Page<SocialProviderSecretAuditVO>
     */
    Page<SocialProviderSecretAuditVO> page(Page<SocialProviderSecretAudit> page, SocialProviderSecretAuditDTO socialProviderSecretAuditDto);


    /**
     * 社交供应商密钥审计集合条件查询
     *
     * @param socialProviderSecretAuditDto 社交供应商密钥审计DTO查询对象
     * @return List<SocialProviderSecretAuditVO>
     */
    List<SocialProviderSecretAuditVO> list(SocialProviderSecretAuditDTO socialProviderSecretAuditDto);


    /**
     * 根据id查询社交供应商密钥审计
     *
     * @param id id
     * @return SocialProviderSecretAuditVO
     */
    SocialProviderSecretAuditVO getById(Long id);

    /**
     * 新增社交供应商密钥审计
     *
     * @param socialProviderSecretAuditSaveDto 社交供应商密钥审计新增DTO
     * @return boolean
     */
    boolean save(SocialProviderSecretAuditSaveDTO socialProviderSecretAuditSaveDto);


    /**
     * 修改社交供应商密钥审计
     *
     * @param socialProviderSecretAuditUpdateDto 社交供应商密钥审计修改DTO
     * @return boolean
     */
    boolean updateById(SocialProviderSecretAuditUpdateDTO socialProviderSecretAuditUpdateDto);


    /**
     * 根据id删除社交供应商密钥审计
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
     * @param socialProviderSecretAuditDto 社交供应商密钥审计导出DTO
     * @param response                     http response
     */
    void exportData(SocialProviderSecretAuditDTO socialProviderSecretAuditDto, HttpServletResponse response);
}
