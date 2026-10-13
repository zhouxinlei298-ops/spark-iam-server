package org.apollo.oauth.administration.organization.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import javax.servlet.http.HttpServletResponse;
import org.apollo.oauth.administration.organization.application.model.EnterpriseSubjectDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseSubjectSaveDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseSubjectUpdateDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseSubjectVO;
import org.apollo.oauth.administration.organization.infrastructure.entity.EnterpriseSubject;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 企业基本户信息 服务类
 * </p>
 *
 * @author lxy
 * @since 2024-09-03
 */
public interface EnterpriseSubjectService {


    /**
     * 企业基本户信息分页条件查询
     *
     * @param page                  分页入参
     * @param enterpriseSubjectDto: 企业基本户信息DTO分页查询对象
     * @return Page<EnterpriseSubjectVO>
     */
    Page<EnterpriseSubjectVO> page(Page<EnterpriseSubject> page, EnterpriseSubjectDTO enterpriseSubjectDto);


    /**
     * 企业基本户信息集合条件查询
     *
     * @param enterpriseSubjectDto: 企业基本户信息DTO查询对象
     * @return List<EnterpriseSubjectVO>
     */
    List<EnterpriseSubjectVO> list(EnterpriseSubjectDTO enterpriseSubjectDto);


    /**
     * 根据id查询企业基本户信息
     *
     * @param id id
     * @return EnterpriseSubjectVO
     */
    EnterpriseSubjectVO getById(Long id);

    /**
     * 新增企业基本户信息
     *
     * @param enterpriseSubjectSaveDto 企业基本户信息新增DTO
     * @return boolean
     */
    boolean save(EnterpriseSubjectSaveDTO enterpriseSubjectSaveDto);


    /**
     * 修改企业基本户信息
     *
     * @param enterpriseSubjectUpdateDto 企业基本户信息修改DTO
     * @return boolean
     */
    boolean updateById(EnterpriseSubjectUpdateDTO enterpriseSubjectUpdateDto);


    /**
     * 根据id删除企业基本户信息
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
     * @param enterpriseSubjectDto 企业基本户信息导出DTO
     * @param response             http response
     */
    void exportData(EnterpriseSubjectDTO enterpriseSubjectDto, HttpServletResponse response);

    /**
     * 根据社会企业信用代码查询基本户
     *
     * @param code 编码参数
     * @return 结果对象
     */
    EnterpriseSubjectVO getByCode(String code);
}
