package com.github.sparkzxl.oauth.administration.authentication.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;
import com.github.sparkzxl.oauth.administration.shared.contract.application.TenantRegistrationMode;

/**
 * <p>
 * 租户注册模式可选项。
 * </p>
 * <p>
 * 数据来自 {@link TenantRegistrationMode} 稳定契约；{@code runtimeEnabled} 与保存校验共用
 * {@link TenantRegistrationMode#isRuntimeEnabled()}，因此管理端不会出现「可选但保存必失败」的模式。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-16 17:50:00
 */
@Data
@NoArgsConstructor
@Accessors(chain = true)
@ApiModel(value = "TenantRegistrationModeOptionVO", description = "租户注册模式可选项")
public class TenantRegistrationModeOptionVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "注册模式编码，如 SELF_SERVICE")
    private String value;

    @ApiModelProperty(value = "管理端展示名")
    private String displayName;

    @ApiModelProperty(value = "本期是否已接入，false 表示可选但保存会被拒绝，或不可选")
    private boolean runtimeEnabled;

    /**
     * 构造注册模式可选项全量目录
     *
     * @return 按契约声明顺序排列的可选项
     */
    public static List<TenantRegistrationModeOptionVO> catalog() {
        List<TenantRegistrationModeOptionVO> options = new ArrayList<>();
        for (TenantRegistrationMode mode : TenantRegistrationMode.values()) {
            options.add(new TenantRegistrationModeOptionVO()
                    .setValue(mode.code())
                    .setDisplayName(mode.displayName())
                    .setRuntimeEnabled(mode.isRuntimeEnabled()));
        }
        return Collections.unmodifiableList(options);
    }
}
