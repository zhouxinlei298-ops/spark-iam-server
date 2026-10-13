package org.apollo.oauth.administration.sociallogin.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apollo.oauth.administration.sociallogin.infrastructure.entity.SocialProviderSecretAudit;

/**
 * <p>
 * 社交供应商密钥审计 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-18 18:52:37
 */
@Mapper
public interface SocialProviderSecretAuditMapper extends BaseMapper<SocialProviderSecretAudit> {

}
