package com.github.sparkzxl.oauth.administration.platform.application.service;

import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.TemplateRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.Template;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import com.github.sparkzxl.oauth.administration.shared.domain.model.attribute.AttributeSubjectType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 主体类型模板默认数据确保服务
 * </p>
 *
 * <p>保证当前租户对 {@link AttributeSubjectType} 的每个主体类型都存在一份模板行：
 * 新租户由初始化引导补齐，历史租户在管理端模板查询时懒补齐。模板编码是服务端封闭枚举，
 * 租户不可自建其他编码，因此缺行只可能是历史数据或引导版本落后，按编码查缺补插即可收敛。</p>
 *
 * <p>幂等策略：与主体默认数据服务一致，按编码查存在性后插入，已存在则跳过；
 * 进程内每租户仅确保一次，配合 sys_template 租户级编码唯一索引兜底并发插入。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-24
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TemplateSubjectDefaultsService {

    private final TemplateRepository templateRepository;

    private final CurrentTenantProvider currentTenantProvider;

    /** 每租户仅确保一次的进程内收敛标记，避免管理端高频分页并发触发重复插入 */
    private final Set<String> ensuredTenants = ConcurrentHashMap.newKeySet();

    /**
     * 确保当前租户存在全部主体类型模板（幂等）。
     *
     * <p>单个模板插入失败不阻断其余主体类型，仅记录告警；缺项表现为该主体类型暂不可配置扩展属性，
     * 下次触发时自动重试。</p>
     */
    @Transactional(propagation = Propagation.REQUIRED, rollbackFor = Exception.class)
    public void ensureSubjectTemplates() {
        String tenantId = currentTenantProvider.currentTenantId();
        if (tenantId == null || !ensuredTenants.add(tenantId)) {
            return;
        }
        for (AttributeSubjectType subjectType : AttributeSubjectType.values()) {
            ensureTemplate(subjectType);
        }
    }

    /**
     * 确保指定主体类型的模板行存在并返回（幂等）。
     *
     * <p>供模板字段保存等写路径调用：字段必须挂在模板行上，缺行时按枚举补建默认行，
     * 保证字段保存不依赖「管理端先触发过全量补齐」。并发首建由唯一索引兜底，
     * 插入冲突时回落为查询既有行。</p>
     *
     * @param templateCode 模板编码参数，忽略大小写
     * @return 模板行结果
     */
    @Transactional(propagation = Propagation.REQUIRED, rollbackFor = Exception.class)
    public Template ensureTemplateByCode(String templateCode) {
        String normalized = templateCode == null ? null : templateCode.toLowerCase(Locale.ROOT);
        AttributeSubjectType subjectType = AttributeSubjectType.fromCode(normalized);
        ArgumentAssert.isTrue(subjectType != null,
                "不支持的模板编码「" + templateCode + "」，允许的主体类型：" + AttributeSubjectType.joinedCodes());
        Template existing = templateRepository.getByTemplateCode(normalized);
        if (existing != null) {
            return existing;
        }
        try {
            insertTemplate(subjectType);
        } catch (Exception e) {
            log.warn("补齐主体类型模板「{}」插入未成功，回落查询既有行", normalized, e);
        }
        Template fallback = templateRepository.getByTemplateCode(normalized);
        ArgumentAssert.notNull(fallback, "主体类型「" + subjectType.getName() + "」的模板补齐失败");
        return fallback;
    }

    private void ensureTemplate(AttributeSubjectType subjectType) {
        try {
            boolean exists = templateRepository.count(new LambdaQueryWrapper<Template>()
                    .eq(Template::getTemplateCode, subjectType.getCode())) > 0;
            if (exists) {
                return;
            }
            insertTemplate(subjectType);
        } catch (Exception e) {
            log.warn("确保主体类型模板「{}」失败，继续处理其余主体类型", subjectType.getCode(), e);
        }
    }

    private void insertTemplate(AttributeSubjectType subjectType) {
        templateRepository.save(new Template()
                .setTemplateId(IdUtil.fastSimpleUUID())
                .setTemplateCode(subjectType.getCode())
                .setTemplateName(subjectType.getName() + "模板")
                .setSort(subjectType.ordinal() + 1)
                .setVersion(1)
                .setStatus(true));
    }
}
