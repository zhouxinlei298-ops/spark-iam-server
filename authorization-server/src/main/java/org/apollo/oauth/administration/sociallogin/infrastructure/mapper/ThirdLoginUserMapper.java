package org.apollo.oauth.administration.sociallogin.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apollo.oauth.administration.sociallogin.infrastructure.entity.ThirdLoginUser;

/**
 * <p>
 * 三方登录用户 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-04-28
 */
@Mapper
public interface ThirdLoginUserMapper extends BaseMapper<ThirdLoginUser> {

    /**
     * 查询UuidAnd手机号列表。
     *
     * @param uuid         uuid参数
     * @param mobile       手机号参数
     * @param activeStatus 激活状态参数
     * @return 结果列表，无匹配记录时为空
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT * FROM sys_third_login_user WHERE uuid = #{uuid} and mobile = #{mobile} " +
            "and active_status = #{activeStatus} and is_delete = 0;")
    List<ThirdLoginUser> listByUuidAndMobile(@Param("uuid") String uuid, @Param("mobile") String mobile, @Param("activeStatus") Boolean activeStatus);

}
