package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ScopeClaimMapperDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ScopeClaimMapperSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ScopeClaimMapperUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ScopeClaimMapperVO;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ScopeClaimMapper;

/**
 * <p>
 * Scope扩展声明映射器 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:01:24
 */
public interface ScopeClaimMapperService {


    /**
     * Scope扩展声明映射器分页条件查询
     *
     * @param page                 分页入参
     * @param scopeClaimMapperDto Scope扩展声明映射器DTO分页查询对象
     * @return Page<ScopeClaimMapperVO>
     */
    Page<ScopeClaimMapperVO> page(Page<ScopeClaimMapper> page, ScopeClaimMapperDTO scopeClaimMapperDto);


    /**
     * Scope扩展声明映射器集合条件查询
     *
     * @param scopeClaimMapperDto Scope扩展声明映射器DTO查询对象
     * @return List<ScopeClaimMapperVO>
     */
    List<ScopeClaimMapperVO> list(ScopeClaimMapperDTO scopeClaimMapperDto);


    /**
     * 根据id查询Scope扩展声明映射器
     *
     * @param id id
     * @return ScopeClaimMapperVO
     */
    ScopeClaimMapperVO getById(Long id);

    /**
     * 新增Scope扩展声明映射器
     *
     * @param scopeClaimMapperSaveDto Scope扩展声明映射器新增DTO
     * @return boolean
     */
    boolean save(ScopeClaimMapperSaveDTO scopeClaimMapperSaveDto);


    /**
     * 修改Scope扩展声明映射器
     *
     * @param scopeClaimMapperUpdateDto Scope扩展声明映射器修改DTO
     * @return boolean
     */
    boolean updateById(ScopeClaimMapperUpdateDTO scopeClaimMapperUpdateDto);


    /**
     * 根据id删除Scope扩展声明映射器
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);

}
