package com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssSealedCredential;

/**
 * OSS服务账号密文 Mapper 接口
 *
 * @author zhouxinlei
 * @see OssSealedCredential
 * @since 2026-10-08
 */
@Mapper
public interface OssSealedCredentialMapper extends BaseMapper<OssSealedCredential> {

    /**
     * 登记不可变的凭据密文，参与当前配置管理事务。
     *
     * @param reference 随机生成的密封凭据引用
     * @param envelope  密钥环认证加密后的凭据文档
     * @return 实际影响行数，成功时为1
     */
    int insertEnvelope(@Param("reference") String reference, @Param("envelope") String envelope);

    /**
     * 按完整引用读取凭据密文，禁止通过管理面返回。
     *
     * @param reference 密封凭据引用
     * @return 凭据密文，不存在时返回null
     */
    String findEnvelope(@Param("reference") String reference);
}
