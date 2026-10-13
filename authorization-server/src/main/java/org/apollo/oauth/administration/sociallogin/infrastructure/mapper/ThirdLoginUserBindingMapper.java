package org.apollo.oauth.administration.sociallogin.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserAccountDTO;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserAccountVO;
import org.apollo.oauth.administration.sociallogin.infrastructure.entity.ThirdLoginUserBinding;

/**
 * 第三方登录用户绑定Mapper 接口。
 *
 * @author zhouxinlei
 * @since 2026-08-16
 */
@Mapper
@InterceptorIgnore(tenantLine = "true")
public interface ThirdLoginUserBindingMapper extends BaseMapper<ThirdLoginUserBinding> {

    /**
     * 分页读取三方登录账号及绑定关系，分页与总数由分页插件处理。
     *
     * @param page  分页参数
     * @param query 账号与绑定查询条件
     * @return 分页结果
     */
    Page<ThirdLoginUserAccountVO> pageAccounts(Page<ThirdLoginUserAccountVO> page,
                                               @Param("query") ThirdLoginUserAccountDTO query);
}
