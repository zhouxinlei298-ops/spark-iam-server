package com.github.sparkzxl.oauth.iam.authorization.application.sensitive;

import java.util.Optional;

/**
 * 敏感操作目标展示标签端口：把操作引用（如用户主键）解析为可辨识的展示名，用于弹窗摘要（信任锚）。
 *
 * <p>标签只参与摘要展示，不参与操作哈希与证据绑定；解析由服务端按已绑定的引用完成，不信任前端传入的显示名。
 * 无法解析时返回空，摘要回落为原始引用（fail-safe：只影响可读性，不影响验证语义）。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-01
 */
public interface SensitiveOperationTargetLabelProvider {

    /**
     * 解析操作目标的展示标签。
     *
     * @param type      场景
     * @param reference 操作引用
     * @return 展示标签；无法解析或场景不适用时为空
     */
    Optional<String> label(SensitiveOperationType type, String reference);
}
