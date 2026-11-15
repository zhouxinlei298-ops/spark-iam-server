package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import javax.servlet.http.HttpServletResponse;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderConfigDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderConfigSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderConfigUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.SocialProviderConfigVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.SocialProviderConfig;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 社交供应商配置 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-18 17:23:16
 */
public interface SocialProviderConfigService {


    /**
     * 社交供应商配置分页条件查询
     *
     * @param page                     分页入参
     * @param socialProviderConfigDto 社交供应商配置DTO分页查询对象
     * @return Page<SocialProviderConfigVO>
     */
    Page<SocialProviderConfigVO> page(Page<SocialProviderConfig> page, SocialProviderConfigDTO socialProviderConfigDto);


    /**
     * 社交供应商配置集合条件查询
     *
     * @param socialProviderConfigDto 社交供应商配置DTO查询对象
     * @return List<SocialProviderConfigVO>
     */
    List<SocialProviderConfigVO> list(SocialProviderConfigDTO socialProviderConfigDto);


    /**
     * 根据id查询社交供应商配置
     *
     * @param id id
     * @return SocialProviderConfigVO
     */
    SocialProviderConfigVO getById(Long id);

    /**
     * 新增社交供应商配置
     *
     * @param socialProviderConfigSaveDto 社交供应商配置新增DTO
     * @return boolean
     */
    boolean save(SocialProviderConfigSaveDTO socialProviderConfigSaveDto);


    /**
     * 修改社交供应商配置
     *
     * @param socialProviderConfigUpdateDto 社交供应商配置修改DTO
     * @return boolean
     */
    boolean updateById(SocialProviderConfigUpdateDTO socialProviderConfigUpdateDto);

    /**
     * 启用或禁用社交供应商配置。
     *
     * @param id      配置 ID
     * @param enabled 是否启用
     * @return 是否更新成功
     */
    boolean updateStatus(Long id, boolean enabled);


    /**
     * 根据id删除社交供应商配置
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
     * @param socialProviderConfigDto 社交供应商配置导出DTO
     * @param response                http response
     */
    void exportData(SocialProviderConfigDTO socialProviderConfigDto, HttpServletResponse response);
}
