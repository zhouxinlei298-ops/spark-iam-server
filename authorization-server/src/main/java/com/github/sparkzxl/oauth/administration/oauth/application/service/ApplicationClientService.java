package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import javax.servlet.http.HttpServletResponse;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientVO;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClient;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 应用客户端配置 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-04-26
 */
public interface ApplicationClientService {


    /**
     * 应用客户端配置分页条件查询
     *
     * @param page                  分页入参
     * @param applicationClientDto 应用客户端配置DTO分页查询对象
     * @return Page<ApplicationClientVO>
     */
    Page<ApplicationClientVO> page(Page<ApplicationClient> page, ApplicationClientDTO applicationClientDto);


    /**
     * 应用客户端配置集合条件查询
     *
     * @param applicationClientDto 应用客户端配置DTO查询对象
     * @return List<ApplicationClientVO>
     */
    List<ApplicationClientVO> list(ApplicationClientDTO applicationClientDto);


    /**
     * 根据id查询应用客户端配置
     *
     * @param id id
     * @return ApplicationClientVO
     */
    ApplicationClientVO getById(Long id);

    /**
     * 根据应用ID查询应用客户端配置
     *
     * @param appId 应用ID
     * @return ApplicationClientVO
     */
    ApplicationClientVO getByAppId(String appId);

    /**
     * 新增应用客户端配置
     *
     * @param applicationClientSaveDto 应用客户端配置新增DTO
     * @return boolean
     */
    boolean save(ApplicationClientSaveDTO applicationClientSaveDto);


    /**
     * 修改应用客户端配置
     *
     * @param applicationClientUpdateDto 应用客户端配置修改DTO
     * @return boolean
     */
    boolean updateById(ApplicationClientUpdateDTO applicationClientUpdateDto);


    /**
     * 根据id删除应用客户端配置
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
     * @param applicationClientDto 应用客户端配置导出DTO
     * @param response             http response
     */
    void exportData(ApplicationClientDTO applicationClientDto, HttpServletResponse response);
}
