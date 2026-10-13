package org.apollo.oauth.administration.application.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apollo.oauth.administration.application.infrastructure.entity.ApplicationClientFlowBinding;

/**
 * <p>
 * 客户端Flow绑定 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 16:32:48
 */
@Mapper
public interface ApplicationClientFlowBindingMapper extends BaseMapper<ApplicationClientFlowBinding> {

}
