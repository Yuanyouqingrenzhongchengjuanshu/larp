package com.glowxq.triflow.business.larp.mapper;

import com.glowxq.triflow.business.larp.entity.LarpPlotClue;
import com.mybatisflex.core.BaseMapper;
import com.mybatisflex.core.query.QueryWrapper;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface LarpPlotClueMapper extends BaseMapper<LarpPlotClue> {

    default List<LarpPlotClue> selectByVersionId(Long versionId) {
        QueryWrapper queryWrapper = QueryWrapper.create()
                                                .from(LarpPlotClue.class)
                                                .eq(LarpPlotClue::getScriptVersionId, versionId)
                                                .orderBy(LarpPlotClue::getId, true);
        return selectListByQuery(queryWrapper);
    }

    default long countByVersionId(Long versionId) {
        QueryWrapper queryWrapper = QueryWrapper.create()
                                                .from(LarpPlotClue.class)
                                                .eq(LarpPlotClue::getScriptVersionId, versionId);
        return selectCountByQuery(queryWrapper);
    }

    default int deleteByVersionId(Long versionId) {
        QueryWrapper queryWrapper = QueryWrapper.create()
                                                .from(LarpPlotClue.class)
                                                .eq(LarpPlotClue::getScriptVersionId, versionId);
        return deleteByQuery(queryWrapper);
    }
}
