package com.github.sparkzxl.oauth.administration.platform.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowResolutionAuditDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowResolutionAuditSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowResolutionAuditUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowResolutionAuditVO;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.FlowResolutionAudit;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * Flow解析审计 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 17:37:38
 */
@Mapper
public interface FlowResolutionAuditConvert {

    FlowResolutionAuditConvert INSTANCE = Mappers.getMapper(FlowResolutionAuditConvert.class);

    /**
     * flowResolutionAuditDto转换为FlowResolutionAudit
     *
     * @param flowResolutionAuditDto Flow解析审计DTO对象
     * @return FlowResolutionAudit
     */
    FlowResolutionAudit convertFlowResolutionAudit(FlowResolutionAuditDTO flowResolutionAuditDto);

    /**
     * flowResolutionAuditSaveDto转换为FlowResolutionAudit
     *
     * @param flowResolutionAuditSaveDto Flow解析审计保存对象
     * @return FlowResolutionAudit
     */
    FlowResolutionAudit convertFlowResolutionAudit(FlowResolutionAuditSaveDTO flowResolutionAuditSaveDto);

    /**
     * flowResolutionAuditUpdateDto转换为FlowResolutionAudit
     *
     * @param flowResolutionAuditUpdateDto Flow解析审计更新对象
     * @return FlowResolutionAudit
     */
    FlowResolutionAudit convertFlowResolutionAudit(FlowResolutionAuditUpdateDTO flowResolutionAuditUpdateDto);

    /**
     * FlowResolutionAudit转换为FlowResolutionAuditVO
     *
     * @param flowResolutionAudit Flow解析审计DTO对象
     * @return FlowResolutionAuditVO
     */
    FlowResolutionAuditVO convertFlowResolutionAuditVo(FlowResolutionAudit flowResolutionAudit);

    /**
     * flowResolutionAudit列表转换为FlowResolutionAuditVO列表
     *
     * @param flowResolutionAuditList Flow解析审计列表
     * @return List<FlowResolutionAuditVO>
     */
    List<FlowResolutionAuditVO> convertFlowResolutionAuditVoList(List<FlowResolutionAudit> flowResolutionAuditList);

    /**
     * Flow解析审计分页对象转换为FlowResolutionAuditVO分页对象
     *
     * @param flowResolutionAuditPage Flow解析审计分页对象
     * @return Page<FlowResolutionAuditVO>
     */
    Page<FlowResolutionAuditVO> convertFlowResolutionAuditVoPage(Page<FlowResolutionAudit> flowResolutionAuditPage);
}
