package com.github.sparkzxl.oauth.administration.oauth.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientScopeDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientScopeSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientScopeUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientScopeVO;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientScope;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 客户端Scope关联表 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Mapper
public interface ApplicationClientScopeConvert {

    ApplicationClientScopeConvert INSTANCE = Mappers.getMapper(ApplicationClientScopeConvert.class);

    /**
     * applicationClientScopeDto转换为ApplicationClientScope
     *
     * @param applicationClientScopeDto 客户端Scope关联表DTO对象
     * @return ApplicationClientScope
     */
    ApplicationClientScope convertApplicationClientScope(ApplicationClientScopeDTO applicationClientScopeDto);

    /**
     * applicationClientScopeSaveDto转换为ApplicationClientScope
     *
     * @param applicationClientScopeSaveDto 客户端Scope关联表保存对象
     * @return ApplicationClientScope
     */
    ApplicationClientScope convertApplicationClientScope(ApplicationClientScopeSaveDTO applicationClientScopeSaveDto);

    /**
     * applicationClientScopeUpdateDto转换为ApplicationClientScope
     *
     * @param applicationClientScopeUpdateDto 客户端Scope关联表更新对象
     * @return ApplicationClientScope
     */
    ApplicationClientScope convertApplicationClientScope(ApplicationClientScopeUpdateDTO applicationClientScopeUpdateDto);

    /**
     * ApplicationClientScope转换为ApplicationClientScopeVO
     *
     * @param applicationClientScope 客户端Scope关联表DTO对象
     * @return ApplicationClientScopeVO
     */
    ApplicationClientScopeVO convertApplicationClientScopeVo(ApplicationClientScope applicationClientScope);

    /**
     * applicationClientScope列表转换为ApplicationClientScopeVO列表
     *
     * @param applicationClientScopeList 客户端Scope关联表列表
     * @return List<ApplicationClientScopeVO>
     */
    List<ApplicationClientScopeVO> convertApplicationClientScopeVoList(List<ApplicationClientScope> applicationClientScopeList);

    /**
     * 客户端Scope关联表分页对象转换为ApplicationClientScopeVO分页对象
     *
     * @param applicationClientScopePage 客户端Scope关联表分页对象
     * @return Page<ApplicationClientScopeVO>
     */
    Page<ApplicationClientScopeVO> convertApplicationClientScopeVoPage(Page<ApplicationClientScope> applicationClientScopePage);
}
