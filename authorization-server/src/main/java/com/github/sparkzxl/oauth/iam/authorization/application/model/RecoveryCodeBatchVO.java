package com.github.sparkzxl.oauth.iam.authorization.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lombok.Getter;

/**
 * <p>
 * 恢复码生成响应。
 * </p>
 * <p>
 * 明文恢复码只允许出现在本次响应体中，响应必须为 no-store；服务端只持久化摘要。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
@Getter
@ApiModel(value = "RecoveryCodeBatchVO", description = "恢复码生成响应")
public class RecoveryCodeBatchVO {

    @ApiModelProperty("仅本次展示的明文恢复码")
    private final List<String> codes;
    @ApiModelProperty("生成时间")
    private final LocalDateTime generatedAt;

    /**
     * 创建恢复码批次响应。
     *
     * @param codes       明文恢复码
     * @param generatedAt 生成时间
     */
    public RecoveryCodeBatchVO(List<String> codes, LocalDateTime generatedAt) {
        this.codes = codes == null ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(codes));
        this.generatedAt = generatedAt;
    }
}
