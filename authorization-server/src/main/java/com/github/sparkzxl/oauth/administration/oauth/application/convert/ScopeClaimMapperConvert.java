package com.github.sparkzxl.oauth.administration.oauth.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ScopeClaimMapperDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ScopeClaimMapperSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ScopeClaimMapperUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ScopeClaimMapperVO;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ScopeClaimMapper;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * Scope扩展声明映射器 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:01:24
 */
@Mapper
public interface ScopeClaimMapperConvert {

    ScopeClaimMapperConvert INSTANCE = Mappers.getMapper(ScopeClaimMapperConvert.class);

    /**
     * scopeClaimMapperDto转换为ScopeClaimMapper
     *
     * @param scopeClaimMapperDto Scope扩展声明映射器DTO对象
     * @return ScopeClaimMapper
     */
    ScopeClaimMapper convertScopeClaimMapper(ScopeClaimMapperDTO scopeClaimMapperDto);

    /**
     * scopeClaimMapperSaveDto转换为ScopeClaimMapper
     *
     * @param scopeClaimMapperSaveDto Scope扩展声明映射器保存对象
     * @return ScopeClaimMapper
     */
    ScopeClaimMapper convertScopeClaimMapper(ScopeClaimMapperSaveDTO scopeClaimMapperSaveDto);

    /**
     * scopeClaimMapperUpdateDto转换为ScopeClaimMapper
     *
     * @param scopeClaimMapperUpdateDto Scope扩展声明映射器更新对象
     * @return ScopeClaimMapper
     */
    ScopeClaimMapper convertScopeClaimMapper(ScopeClaimMapperUpdateDTO scopeClaimMapperUpdateDto);

    /**
     * ScopeClaimMapper转换为ScopeClaimMapperVO
     *
     * @param scopeClaimMapper Scope扩展声明映射器DTO对象
     * @return ScopeClaimMapperVO
     */
    ScopeClaimMapperVO convertScopeClaimMapperVo(ScopeClaimMapper scopeClaimMapper);

    /**
     * scopeClaimMapper列表转换为ScopeClaimMapperVO列表
     *
     * @param scopeClaimMapperList Scope扩展声明映射器列表
     * @return List<ScopeClaimMapperVO>
     */
    List<ScopeClaimMapperVO> convertScopeClaimMapperVoList(List<ScopeClaimMapper> scopeClaimMapperList);

    /**
     * Scope扩展声明映射器分页对象转换为ScopeClaimMapperVO分页对象
     *
     * @param scopeClaimMapperPage Scope扩展声明映射器分页对象
     * @return Page<ScopeClaimMapperVO>
     */
    Page<ScopeClaimMapperVO> convertScopeClaimMapperVoPage(Page<ScopeClaimMapper> scopeClaimMapperPage);
}
