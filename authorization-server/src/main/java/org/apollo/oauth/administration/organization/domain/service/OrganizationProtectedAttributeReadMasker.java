package org.apollo.oauth.administration.organization.domain.service;

import java.util.List;
import org.apollo.oauth.administration.organization.infrastructure.entity.OrganizationAttribute;

/**
 * 组织动态属性出站掩码边界。
 *
 * <p>实现必须只读取投影表中的掩码，不得解密业务密文；受保护属性行非空而投影缺失时必须失败。</p>
 *
 * @author zhouxinlei
 * @since 2026-08-16
 */
public interface OrganizationProtectedAttributeReadMasker {

    /**
     * 掩码一批可能不完整的属性行，用于分页和单行读取。
     *
     * @param attributes 属性参数
     * @return 结果列表，无匹配记录时为空
     */
    List<OrganizationAttribute> mask(List<OrganizationAttribute> attributes);

    /**
     * 掩码一批完整属性行；投影存在而属性行缺失时必须 fail closed。
     *
     * @param attributes 属性参数
     * @return 结果列表，无匹配记录时为空
     */
    List<OrganizationAttribute> maskComplete(List<OrganizationAttribute> attributes);
}
