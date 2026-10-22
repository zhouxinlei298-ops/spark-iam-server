package org.apollo.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import javax.servlet.http.HttpServletResponse;
import org.apollo.oauth.administration.principal.application.model.*;
import org.apollo.oauth.administration.oauth.application.model.*;
import org.apollo.oauth.administration.principal.application.model.*;
import org.apollo.oauth.administration.principal.application.model.UserVO;
import org.apollo.oauth.administration.principal.application.model.*;
import org.apollo.oauth.administration.principal.application.model.EnterpriseVO;
import org.apollo.oauth.administration.principal.infrastructure.entity.Enterprise;
import org.apollo.oauth.administration.authentication.application.model.*;
import org.apollo.oauth.administration.oauth.application.model.*;
import org.apollo.oauth.administration.platform.application.model.*;
import org.apollo.oauth.administration.principal.application.model.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 企业信息表 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-06-02
 */
public interface EnterpriseService {


    /**
     * 企业信息表分页条件查询
     *
     * @param page           分页入参
     * @param enterpriseDto 企业信息表DTO分页查询对象
     * @return Page<EnterpriseVO>
     */
    Page<EnterpriseVO> page(Page<Enterprise> page, EnterpriseDTO enterpriseDto);


    /**
     * 企业信息表集合条件查询
     *
     * @param enterpriseDto 企业信息表DTO查询对象
     * @return List<EnterpriseVO>
     */
    List<EnterpriseVO> list(EnterpriseDTO enterpriseDto);

    /**
     * 查询企业信息普通管理展示列表。
     *
     * @param enterpriseDto 企业信息查询对象
     * @return 企业信息展示列表，最多返回 500 条主记录
     */
    List<EnterpriseVO> listForManagement(EnterpriseDTO enterpriseDto);


    /**
     * 根据id查询企业信息表
     *
     * @param id id
     * @return EnterpriseVO
     */
    EnterpriseVO getById(Long id);

    /**
     * 新增企业信息表
     *
     * @param enterpriseSaveDto 企业信息表新增DTO
     * @return boolean
     */
    boolean save(EnterpriseSaveDTO enterpriseSaveDto);


    /**
     * 修改企业信息表
     *
     * @param enterpriseUpdateDto 企业信息表修改DTO
     * @return boolean
     */
    boolean updateById(EnterpriseUpdateDTO enterpriseUpdateDto);


    /**
     * 根据id删除企业信息表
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
     * @param enterpriseDto 企业信息表导出DTO
     * @param response      http response
     */
    void exportData(EnterpriseDTO enterpriseDto, HttpServletResponse response);

    /**
     * 批量保存企业及资质信息
     *
     * @param saveDtoList 企业及资质保存DTO对象列表
     */
    void saveEnterpriseAndQualificationBatch(List<EnterpriseAndQualificationSaveDTO> saveDtoList);

    /**
     * 根据统一社会信用代码查询企业信息
     *
     * @param socialCreditCode 统一社会信用代码
     * @return EnterpriseVO
     */
    EnterpriseVO getByCode(String socialCreditCode);

    /**
     * 企业信息注册
     *
     * @param enterpriseSaveDto 企业信息表保存对象
     * @return boolean
     */
    boolean registerEnterprise(EnterpriseSaveDTO enterpriseSaveDto);

    /**
     * 企业用户信息注册
     *
     * @param enterpriseUserRegisterDto 企业用户信息保存对象
     * @return EnterpriseVO
     */
    EnterpriseVO registerEnterpriseUser(EnterpriseUserRegisterDTO enterpriseUserRegisterDto);

    /**
     * 企业用户列表查询
     *
     * @param enterpriseDto 企业信息表DTO查询对象
     * @return List<UserVO>
     */
    List<UserVO> enterpriseUserList(EnterpriseDTO enterpriseDto);

    /**
     * 企业缓存
     *
     * @return Boolean
     */
    Boolean enterpriseCache();
}
