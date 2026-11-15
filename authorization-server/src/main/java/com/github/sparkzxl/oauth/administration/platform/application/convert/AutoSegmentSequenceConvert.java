package com.github.sparkzxl.oauth.administration.platform.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.model.AutoSegmentSequenceDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.AutoSegmentSequenceSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.AutoSegmentSequenceUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.AutoSegmentSequenceVO;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.AutoSegmentSequence;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Mapper
public interface AutoSegmentSequenceConvert {

    AutoSegmentSequenceConvert INSTANCE = Mappers.getMapper(AutoSegmentSequenceConvert.class);

    /**
     * segmentIdDto转换为SegmentId
     *
     * @param autoSegmentSequenceDto DTO对象
     * @return AutoSegmentSequence
     */
    AutoSegmentSequence convertSegmentId(AutoSegmentSequenceDTO autoSegmentSequenceDto);

    /**
     * segmentIdSaveDto转换为SegmentId
     *
     * @param autoSegmentSequenceSaveDto 保存对象
     * @return AutoSegmentSequence
     */
    AutoSegmentSequence convertSegmentId(AutoSegmentSequenceSaveDTO autoSegmentSequenceSaveDto);

    /**
     * segmentIdUpdateDto转换为SegmentId
     *
     * @param autoSegmentSequenceUpdateDto 更新对象
     * @return AutoSegmentSequence
     */
    AutoSegmentSequence convertSegmentId(AutoSegmentSequenceUpdateDTO autoSegmentSequenceUpdateDto);

    /**
     * SegmentId转换为SegmentIdVO
     *
     * @param autoSegmentSequence DTO对象
     * @return SegmentIdVO
     */
    AutoSegmentSequenceVO convertSegmentIdVo(AutoSegmentSequence autoSegmentSequence);

    /**
     * segmentId列表转换为SegmentIdVO列表
     *
     * @param autoSegmentSequenceList 列表
     * @return List<SegmentIdVO>
     */
    List<AutoSegmentSequenceVO> convertSegmentIdVoList(List<AutoSegmentSequence> autoSegmentSequenceList);

    /**
     * 分页对象转换为SegmentIdVO分页对象
     *
     * @param page 分页对象
     * @return Page<SegmentIdVO>
     */
    Page<AutoSegmentSequenceVO> convertSegmentIdVoPage(Page<AutoSegmentSequence> page);
}
