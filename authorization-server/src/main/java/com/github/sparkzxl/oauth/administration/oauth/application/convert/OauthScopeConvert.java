package com.github.sparkzxl.oauth.administration.oauth.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.oauth.application.model.OauthScopeDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.OauthScopeSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.OauthScopeUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.OauthScopeVO;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.OauthScope;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 全局Scope目录 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 09:58:26
 */
@Mapper
public interface OauthScopeConvert {

    OauthScopeConvert INSTANCE = Mappers.getMapper(OauthScopeConvert.class);

    /**
     * oauthScopeDto转换为OauthScope
     *
     * @param oauthScopeDto 全局Scope目录DTO对象
     * @return OauthScope
     */
    OauthScope convertOauthScope(OauthScopeDTO oauthScopeDto);

    /**
     * oauthScopeSaveDto转换为OauthScope
     *
     * @param oauthScopeSaveDto 全局Scope目录保存对象
     * @return OauthScope
     */
    OauthScope convertOauthScope(OauthScopeSaveDTO oauthScopeSaveDto);

    /**
     * oauthScopeUpdateDto转换为OauthScope
     *
     * @param oauthScopeUpdateDto 全局Scope目录更新对象
     * @return OauthScope
     */
    OauthScope convertOauthScope(OauthScopeUpdateDTO oauthScopeUpdateDto);

    /**
     * OauthScope转换为OauthScopeVO
     *
     * @param oauthScope 全局Scope目录DTO对象
     * @return OauthScopeVO
     */
    OauthScopeVO convertOauthScopeVo(OauthScope oauthScope);

    /**
     * oauthScope列表转换为OauthScopeVO列表
     *
     * @param oauthScopeList 全局Scope目录列表
     * @return List<OauthScopeVO>
     */
    List<OauthScopeVO> convertOauthScopeVoList(List<OauthScope> oauthScopeList);

    /**
     * 全局Scope目录分页对象转换为OauthScopeVO分页对象
     *
     * @param oauthScopePage 全局Scope目录分页对象
     * @return Page<OauthScopeVO>
     */
    Page<OauthScopeVO> convertOauthScopeVoPage(Page<OauthScope> oauthScopePage);
}
