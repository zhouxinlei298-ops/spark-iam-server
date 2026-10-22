package org.apollo.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import javax.servlet.http.HttpServletResponse;
import org.apollo.oauth.administration.principal.application.model.EnterpriseQualificationDTO;
import org.apollo.oauth.administration.principal.application.model.EnterpriseQualificationSaveDTO;
import org.apollo.oauth.administration.principal.application.model.EnterpriseQualificationUpdateDTO;
import org.apollo.oauth.administration.principal.application.model.EnterpriseQualificationVO;
import org.apollo.oauth.administration.principal.infrastructure.entity.EnterpriseQualification;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 企业资质 服务类
 * </p>
 *
 * @author lxy
 * @since 2024-09-03
 */
public interface EnterpriseQualificationService {


    /**
     * 企业资质分页条件查询
     *
     * @param page                        分页入参
     * @param enterpriseQualificationDto 企业资质DTO分页查询对象
     * @return Page<EnterpriseQualificationVO>
     */
    Page<EnterpriseQualificationVO> page(Page<EnterpriseQualification> page, EnterpriseQualificationDTO enterpriseQualificationDto);


    /**
     * 企业资质集合条件查询
     *
     * @param enterpriseQualificationDto 企业资质DTO查询对象
     * @return List<EnterpriseQualificationVO>
     */
    List<EnterpriseQualificationVO> list(EnterpriseQualificationDTO enterpriseQualificationDto);

    /**
     * 查询企业资质普通管理展示列表。
     *
     * @param enterpriseQualificationDto 企业资质查询对象
     * @return 企业资质展示列表，最多返回 500 条主记录
     */
    List<EnterpriseQualificationVO> listForManagement(EnterpriseQualificationDTO enterpriseQualificationDto);


    /**
     * 根据id查询企业资质
     *
     * @param id id
     * @return EnterpriseQualificationVO
     */
    EnterpriseQualificationVO getById(Long id);

    /**
     * 新增企业资质
     *
     * @param enterpriseQualificationSaveDto 企业资质新增DTO
     * @return boolean
     */
    boolean save(EnterpriseQualificationSaveDTO enterpriseQualificationSaveDto);


    /**
     * 修改企业资质
     *
     * @param enterpriseQualificationUpdateDto 企业资质修改DTO
     * @return boolean
     */
    boolean updateById(EnterpriseQualificationUpdateDTO enterpriseQualificationUpdateDto);


    /**
     * 根据id删除企业资质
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
     * @param enterpriseQualificationDto 企业资质导出DTO
     * @param response                   http response
     */
    void exportData(EnterpriseQualificationDTO enterpriseQualificationDto, HttpServletResponse response);
}
