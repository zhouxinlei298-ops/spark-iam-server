package org.apollo.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import org.apollo.oauth.administration.platform.application.model.FlowResolutionAuditDTO;
import org.apollo.oauth.administration.platform.application.model.FlowResolutionAuditSaveDTO;
import org.apollo.oauth.administration.platform.application.model.FlowResolutionAuditUpdateDTO;
import org.apollo.oauth.administration.platform.application.model.FlowResolutionAuditVO;
import org.apollo.oauth.administration.platform.infrastructure.entity.FlowResolutionAudit;

/**
 * <p>
 * Flow解析审计 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 17:37:38
 */
public interface FlowResolutionAuditService {


    /**
     * Flow解析审计分页条件查询
     *
     * @param page                    分页入参
     * @param flowResolutionAuditDto: Flow解析审计DTO分页查询对象
     * @return Page<FlowResolutionAuditVO>
     */
    Page<FlowResolutionAuditVO> page(Page<FlowResolutionAudit> page, FlowResolutionAuditDTO flowResolutionAuditDto);


    /**
     * Flow解析审计集合条件查询
     *
     * @param flowResolutionAuditDto: Flow解析审计DTO查询对象
     * @return List<FlowResolutionAuditVO>
     */
    List<FlowResolutionAuditVO> list(FlowResolutionAuditDTO flowResolutionAuditDto);


    /**
     * 根据id查询Flow解析审计
     *
     * @param id id
     * @return FlowResolutionAuditVO
     */
    FlowResolutionAuditVO getById(Long id);

    /**
     * 新增Flow解析审计
     *
     * @param flowResolutionAuditSaveDto Flow解析审计新增DTO
     * @return boolean
     */
    boolean save(FlowResolutionAuditSaveDTO flowResolutionAuditSaveDto);


    /**
     * 修改Flow解析审计
     *
     * @param flowResolutionAuditUpdateDto Flow解析审计修改DTO
     * @return boolean
     */
    boolean updateById(FlowResolutionAuditUpdateDTO flowResolutionAuditUpdateDto);


    /**
     * 根据id删除Flow解析审计
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);

}
