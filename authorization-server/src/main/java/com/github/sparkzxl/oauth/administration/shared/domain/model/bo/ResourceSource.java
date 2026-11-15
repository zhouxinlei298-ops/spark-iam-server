package com.github.sparkzxl.oauth.administration.shared.domain.model.bo;

import lombok.AllArgsConstructor;
import lombok.Data;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.OperationEnum;

/**
 * 资源触发事件源
 *
 * @author charles.zhou
 * @since 2021-03-08 14:17:10
 */
@Data
@AllArgsConstructor
public class ResourceSource {

    /**
     * curd操作
     */
    private OperationEnum operation;

    /**
     * 新值
     */
    private String newVal;

    /**
     * 旧值
     */
    private String oldVal;

    /**
     * 租户信息code
     */
    private String tenantId;

}
