package com.github.sparkzxl.oauth.protection.application.port;

import java.util.Collection;

/**
 * authorization-server 提供的业务实体注册接口。
 *
 * <p>adapter 只消费 JSON 中的 {@code entityName}，由宿主解析为扫描和字段读写入口。</p>
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
public interface BusinessProtectedEntityRegistry {

    /**
     * 按实体标识解析业务实体类。
     *
     * @param entityName JSON 中的实体标识
     * @return 实体类，未登记时返回 null
     */
    Class<?> entityClass(String entityName);

    /**
     * 返回宿主登记的全部实体标识。
     *
     * @return 实体标识集合
     */
    Collection<String> entityNames();
}
