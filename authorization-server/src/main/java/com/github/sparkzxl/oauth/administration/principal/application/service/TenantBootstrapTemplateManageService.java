package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantBootstrapPlan;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantBootstrapTemplateManageVO;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantBootstrapTemplateUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.TenantBootstrapTemplateRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantBootstrapTemplate;
import com.github.sparkzxl.core.json.JsonUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 租户初始化模板管理应用服务。
 *
 * <p>承载模板查询与更新的业务编排（契约校验、版本递增、停用复活），接口层只做参数转发，
 * 不直接触达仓储与基础设施实体。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-22
 */
@Service
@RequiredArgsConstructor
public class TenantBootstrapTemplateManageService {

    private final TenantBootstrapTemplateRepository tenantBootstrapTemplateRepository;
    private final TenantBootstrapPlanLoader tenantBootstrapPlanLoader;

    /**
     * 查询当前激活的租户初始化模板。
     *
     * <p>未配置激活模板时返回内置契约占位（version=0、启用=false、内容=classpath 契约），
     * 供管理页在回落态展示与编辑。</p>
     *
     * @return 模板管理视图
     */
    public TenantBootstrapTemplateManageVO getActiveTemplate() {
        TenantBootstrapTemplate template = tenantBootstrapTemplateRepository.findActiveByCode(
                TenantBootstrapPlanLoader.STANDARD_TEMPLATE_CODE);
        TenantBootstrapTemplateManageVO vo = new TenantBootstrapTemplateManageVO()
                .setTemplateCode(TenantBootstrapPlanLoader.STANDARD_TEMPLATE_CODE)
                .setStatus(template != null && Integer.valueOf(1).equals(template.getStatus()))
                .setVersion(template == null ? 0 : template.getVersion())
                .setUpdatedAt(template == null ? null : template.getUpdatedAt());
        if (template == null) {
            TenantBootstrapPlan plan = tenantBootstrapPlanLoader.loadFromClasspathContract();
            return vo.setContent(JsonUtils.getJson().toJson(plan));
        }
        return vo.setTemplateName(template.getTemplateName()).setContent(template.getContent());
    }

    /**
     * 更新租户初始化模板：内容经引导契约校验后落库（版本递增），校验失败拒绝保存。
     *
     * <p>按编码定位既有行（含停用）：停用行重新保存=复活；若按「仅查启用行」定位，
     * 停用行会走新建分支插出重复编码行且缺 template_name 违反列约束（002 演练 F-6）。</p>
     *
     * @param updateDto 模板更新参数
     * @return 是否成功
     */
    public Boolean updateTemplate(TenantBootstrapTemplateUpdateDTO updateDto) {
        ArgumentAssert.notBlank(updateDto.getTemplateName(), "模板名称不能为空");
        TenantBootstrapPlan plan = JsonUtils.getJson().toJavaObject(updateDto.getContent(), TenantBootstrapPlan.class);
        tenantBootstrapPlanLoader.validatePlan(plan);
        TenantBootstrapTemplate template = tenantBootstrapTemplateRepository.findByCode(updateDto.getTemplateCode());
        if (template == null) {
            template = new TenantBootstrapTemplate()
                    .setTemplateCode(updateDto.getTemplateCode())
                    .setStatus(1)
                    .setVersion(0);
        }
        template.setTemplateName(updateDto.getTemplateName())
                .setContent(updateDto.getContent())
                .setVersion(template.getVersion() + 1);
        if (updateDto.getStatus() != null) {
            template.setStatus(updateDto.getStatus() ? 1 : 0);
        }
        return tenantBootstrapTemplateRepository.saveOrUpdate(template);
    }
}
