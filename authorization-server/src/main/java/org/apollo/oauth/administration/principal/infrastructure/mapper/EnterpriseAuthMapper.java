package org.apollo.oauth.administration.principal.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apollo.oauth.administration.principal.infrastructure.entity.EnterpriseAuth;

/**
 * <p>
 * 企业认证信息 Mapper 接口
 * </p>
 *
 * @author lianghaibo
 * @since 2023-11-14
 */
@Mapper
public interface EnterpriseAuthMapper extends BaseMapper<EnterpriseAuth> {

}
