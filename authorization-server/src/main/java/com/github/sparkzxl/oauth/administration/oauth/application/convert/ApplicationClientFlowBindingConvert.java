package com.github.sparkzxl.oauth.administration.oauth.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientFlowBindingDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientFlowBindingSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientFlowBindingUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientFlowBindingVO;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientFlowBinding;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 客户端Flow绑定 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 16:32:48
 */
@Mapper
public interface ApplicationClientFlowBindingConvert {

    ApplicationClientFlowBindingConvert INSTANCE = Mappers.getMapper(ApplicationClientFlowBindingConvert.class);

    /**
     * applicationClientFlowBindingDto转换为ApplicationClientFlowBinding
     *
     * @param applicationClientFlowBindingDto 客户端Flow绑定DTO对象
     * @return ApplicationClientFlowBinding
     */
    ApplicationClientFlowBinding convertApplicationClientFlowBinding(ApplicationClientFlowBindingDTO applicationClientFlowBindingDto);

    /**
     * applicationClientFlowBindingSaveDto转换为ApplicationClientFlowBinding
     *
     * @param applicationClientFlowBindingSaveDto 客户端Flow绑定保存对象
     * @return ApplicationClientFlowBinding
     */
    ApplicationClientFlowBinding convertApplicationClientFlowBinding(ApplicationClientFlowBindingSaveDTO applicationClientFlowBindingSaveDto);

    /**
     * applicationClientFlowBindingUpdateDto转换为ApplicationClientFlowBinding
     *
     * @param applicationClientFlowBindingUpdateDto 客户端Flow绑定更新对象
     * @return ApplicationClientFlowBinding
     */
    ApplicationClientFlowBinding convertApplicationClientFlowBinding(ApplicationClientFlowBindingUpdateDTO applicationClientFlowBindingUpdateDto);

    /**
     * ApplicationClientFlowBinding转换为ApplicationClientFlowBindingVO
     *
     * @param applicationClientFlowBinding 客户端Flow绑定DTO对象
     * @return ApplicationClientFlowBindingVO
     */
    ApplicationClientFlowBindingVO convertApplicationClientFlowBindingVo(ApplicationClientFlowBinding applicationClientFlowBinding);

    /**
     * applicationClientFlowBinding列表转换为ApplicationClientFlowBindingVO列表
     *
     * @param applicationClientFlowBindingList 客户端Flow绑定列表
     * @return List<ApplicationClientFlowBindingVO>
     */
    List<ApplicationClientFlowBindingVO> convertApplicationClientFlowBindingVoList(List<ApplicationClientFlowBinding> applicationClientFlowBindingList);

    /**
     * 客户端Flow绑定分页对象转换为ApplicationClientFlowBindingVO分页对象
     *
     * @param applicationClientFlowBindingPage 客户端Flow绑定分页对象
     * @return Page<ApplicationClientFlowBindingVO>
     */
    Page<ApplicationClientFlowBindingVO> convertApplicationClientFlowBindingVoPage(Page<ApplicationClientFlowBinding> applicationClientFlowBindingPage);
}
