package com.github.sparkzxl.oauth.administration.oauth.application.convert;

import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationResourceVO;
import com.github.sparkzxl.oauth.administration.shared.domain.model.bo.ApplicationResourceBO;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 应用菜单资源 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-05-14
 */
@Mapper
public interface ApplicationResourceConvert {

    ApplicationResourceConvert INSTANCE = Mappers.getMapper(ApplicationResourceConvert.class);

    /**
     * 应用资源聚合对象转换为应用菜单资源VO对象
     *
     * @param applicationResourceBo 应用资源聚合对象
     * @return ApplicationResourceVO
     */
    ApplicationResourceVO convertApplicationResourceVO(ApplicationResourceBO applicationResourceBo);

}
