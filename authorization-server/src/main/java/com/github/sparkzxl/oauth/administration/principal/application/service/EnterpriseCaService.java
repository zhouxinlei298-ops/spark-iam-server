package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import javax.servlet.http.HttpServletResponse;
import com.github.sparkzxl.oauth.administration.principal.application.model.EnterpriseCaDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.EnterpriseCaSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.EnterpriseCaUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.EnterpriseCaVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.EnterpriseCa;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 企业CA信息表 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-08-26
 */
public interface EnterpriseCaService {


    /**
     * 企业CA信息表分页条件查询
     *
     * @param page             分页入参
     * @param enterpriseCaDto 企业CA信息表DTO分页查询对象
     * @return Page<EnterpriseCaVO>
     */
    Page<EnterpriseCaVO> page(Page<EnterpriseCa> page, EnterpriseCaDTO enterpriseCaDto);


    /**
     * 企业CA信息表集合条件查询
     *
     * @param enterpriseCaDto 企业CA信息表DTO查询对象
     * @return List<EnterpriseCaVO>
     */
    List<EnterpriseCaVO> list(EnterpriseCaDTO enterpriseCaDto);


    /**
     * 根据id查询企业CA信息表
     *
     * @param id id
     * @return EnterpriseCaVO
     */
    EnterpriseCaVO getById(Long id);

    /**
     * 新增企业CA信息表
     *
     * @param enterpriseCaSaveDto 企业CA信息表新增DTO
     * @return boolean
     */
    boolean save(EnterpriseCaSaveDTO enterpriseCaSaveDto);


    /**
     * 修改企业CA信息表
     *
     * @param enterpriseCaUpdateDto 企业CA信息表修改DTO
     * @return boolean
     */
    boolean updateById(EnterpriseCaUpdateDTO enterpriseCaUpdateDto);


    /**
     * 根据id删除企业CA信息表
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
     * @param enterpriseCaDto 企业CA信息表导出DTO
     * @param response        http response
     */
    void exportData(EnterpriseCaDTO enterpriseCaDto, HttpServletResponse response);

    /**
     * 根据socialCode查询企业CA信息表
     *
     * @param socialCode socialCode
     * @return List<EnterpriseCaVO>
     */
    List<EnterpriseCaVO> getEnterpriseAuthBySocialCode(String socialCode);

    /**
     * 根据参数查询一个
     *
     * @param enterpriseCaDTO 参数
     * @return EnterpriseCaVO
     */
    EnterpriseCaVO insideGetOneByParam(EnterpriseCaDTO enterpriseCaDTO);
}
