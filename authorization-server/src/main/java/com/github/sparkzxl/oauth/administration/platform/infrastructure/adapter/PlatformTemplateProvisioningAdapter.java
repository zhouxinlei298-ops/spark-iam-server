package com.github.sparkzxl.oauth.administration.platform.infrastructure.adapter;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateProvisioningCommand;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateFieldProvisioningCommand;
import com.github.sparkzxl.oauth.administration.platform.application.port.PlatformTemplateProvisioningPort;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.TemplateRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.TemplateFieldRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.Template;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.TemplateField;
import cn.hutool.core.util.IdUtil;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 模板领域独立负责初始化数据的持久化和字段关联。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Component
@RequiredArgsConstructor
public class PlatformTemplateProvisioningAdapter implements PlatformTemplateProvisioningPort {
    private final TemplateRepository templateRepository;
    private final TemplateFieldRepository templateFieldRepository;

    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void provision(List<TemplateProvisioningCommand> commands,
                          List<TemplateFieldProvisioningCommand> fieldCommands) {
        List<Template> templates = commands.stream().map(command -> {
            Template entity = new Template();
            BeanUtils.copyProperties(command, entity);
            // 契约中的 templateId 只是部署级模板的占位标识；新租户必须生成自己的模板 ID，
            // 复用契约 ID 会造成跨租户同 ID（001 演练 L-1 的产生机制）。
            entity.setTemplateId(IdUtil.fastSimpleUUID());
            return entity;
        }).collect(Collectors.toList());
        templateRepository.saveBatch(templates);
        Map<String, String> templateIds = templates.stream()
                .collect(Collectors.toMap(Template::getTemplateCode, Template::getTemplateId));
        List<TemplateField> fields = fieldCommands.stream().map(command -> {
            TemplateField entity = new TemplateField();
            BeanUtils.copyProperties(command, entity);
            entity.setTemplateId(templateIds.get(command.getTemplateCode()));
            return entity;
        }).collect(Collectors.toList());
        templateFieldRepository.saveBatch(fields);
    }
}
