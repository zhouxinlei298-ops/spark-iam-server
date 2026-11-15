package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.oauth.application.model.OauthScopeDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.OauthScopeSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.OauthScopeUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.OauthScopeVO;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.OauthScope;

/**
 * <p>
 * 全局Scope目录 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 09:58:26
 */
public interface OauthScopeService {


    /**
     * 全局Scope目录分页条件查询
     *
     * @param page           分页入参
     * @param oauthScopeDto 全局Scope目录DTO分页查询对象
     * @return Page<OauthScopeVO>
     */
    Page<OauthScopeVO> page(Page<OauthScope> page, OauthScopeDTO oauthScopeDto);


    /**
     * 全局Scope目录集合条件查询
     *
     * @param oauthScopeDto 全局Scope目录DTO查询对象
     * @return List<OauthScopeVO>
     */
    List<OauthScopeVO> list(OauthScopeDTO oauthScopeDto);


    /**
     * 根据id查询全局Scope目录
     *
     * @param id id
     * @return OauthScopeVO
     */
    OauthScopeVO getById(Long id);

    /**
     * 新增全局Scope目录
     *
     * @param oauthScopeSaveDto 全局Scope目录新增DTO
     * @return boolean
     */
    boolean save(OauthScopeSaveDTO oauthScopeSaveDto);


    /**
     * 修改全局Scope目录
     *
     * @param oauthScopeUpdateDto 全局Scope目录修改DTO
     * @return boolean
     */
    boolean updateById(OauthScopeUpdateDTO oauthScopeUpdateDto);


    /**
     * 根据id删除全局Scope目录
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);

}
