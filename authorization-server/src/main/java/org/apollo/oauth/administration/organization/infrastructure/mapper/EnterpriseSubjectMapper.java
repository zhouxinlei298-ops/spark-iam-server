package org.apollo.oauth.administration.organization.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apollo.oauth.administration.organization.infrastructure.entity.EnterpriseSubject;

/**
 * <p>
 * 企业基本户信息 Mapper 接口
 * </p>
 *
 * @author lxy
 * @since 2024-09-03
 */
@Mapper
public interface EnterpriseSubjectMapper extends BaseMapper<EnterpriseSubject> {

}
