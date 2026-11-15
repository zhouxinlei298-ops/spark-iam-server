package com.github.sparkzxl.oauth.administration.principal.application.service.query;

import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.EnumMap;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.List;
import org.apache.commons.collections4.CollectionUtils;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserPageVO;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.RBACModelEnum;
import org.springframework.stereotype.Component;

/**
 * RBAC 分页装配器工厂。
 *
 * <p>按用户自身 {@code rbacModel} 分组选择装配器，避免同一页中不同权限模型用户的数据串用。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-22
 * @see RBACDataPageAssembler
 */
@Component
public class RBACDataPageAssemblerFactory {

    private final Map<RBACModelEnum, RBACDataPageAssembler> assemblers =
            new EnumMap<>(RBACModelEnum.class);

    /**
     * 使用 Spring 注入的装配器集合构建模型索引。
     *
     * @param assemblerList 所有可用的 RBAC 数据装配器
     */
    public RBACDataPageAssemblerFactory(List<RBACDataPageAssembler> assemblerList) {
        if (CollectionUtils.isNotEmpty(assemblerList)) {
            assemblerList.forEach(assembler -> assemblers.put(assembler.type(), assembler));
        }
    }

    /**
     * 为当前页用户按权限模型分组填充 RBAC 快照。
     *
     * @param records 当前页用户记录
     * @param context 当前页共享的用户关系快照
     */
    public void assemble(List<UserPageVO> records, UserPageEnhanceContext context) {
        if (CollectionUtils.isEmpty(records)) {
            return;
        }
        // 1. 分组依据是用户自身模型，而不是本次查询请求的模型。
        Map<RBACModelEnum, List<UserPageVO>> grouped = records.stream()
                .collect(Collectors.groupingBy(record -> {
                    RBACModelEnum model = RBACModelEnum.getByCode(record.getRbacModel());
                    ArgumentAssert.notNull(model, "用户RBAC权限模型不支持");
                    return model;
                }));
        // 2. 缺少装配器时失败关闭，不能返回不完整或错误的权限快照。
        grouped.forEach((model, modelRecords) -> {
            ArgumentAssert.notNull(model, "用户RBAC权限模型不支持");
            RBACDataPageAssembler assembler = assemblers.get(model);
            ArgumentAssert.notNull(assembler, "用户RBAC分页装配器不支持【{}】", model.getName());
            assembler.assemble(modelRecords, context);
        });
    }
}
