package com.github.sparkzxl.oauth.administration.principal.infrastructure.entity;

import java.io.Serializable;
import lombok.Data;

/**
 * 用户地址
 *
 * @author zhouxinlei
 * @since 2023-05-04 09:39:49
 */
@Data
public class UserAddress implements Serializable {

    private String formatted;
    /**
     * 街道地址
     */
    private String streetAddress;
    /**
     * 本地化：城市或本地组件
     */
    private String locality;

    /**
     * 区域：国家,省，县
     */
    private String region;

    /**
     * 邮政编码或邮政
     */
    private String postalCode;

    /**
     * 国家名称
     */
    private String country;
}
