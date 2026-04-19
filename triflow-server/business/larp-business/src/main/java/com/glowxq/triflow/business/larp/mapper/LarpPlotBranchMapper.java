package com.glowxq.triflow.business.larp.mapper;

import com.glowxq.triflow.business.larp.entity.LarpPlotBranch;
import com.mybatisflex.core.BaseMapper;
import com.mybatisflex.core.query.QueryWrapper;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface LarpPlotBranchMapper extends BaseMapper<LarpPlotBranch> {

    default List<LarpPlotBranch> selectByVersionId(Long versionId) {
        QueryWrapper queryWrapper = QueryWrapper.create()
                                                .from(LarpPlotBranch.class)
                                                .eq(LarpPlotBranch::getScriptVersionId, versionId)
                                                .orderBy(LarpPlotBranch::getId, true);
        return selectListByQuery(queryWrapper);
    }

    default long countByVersionId(Long versionId) {
        QueryWrapper queryWrapper = QueryWrapper.create()
                                                .from(LarpPlotBranch.class)
                                                .eq(LarpPlotBranch::getScriptVersionId, versionId);
        return selectCountByQuery(queryWrapper);
    }

    default int deleteByVersionId(Long versionId) {
        QueryWrapper queryWrapper = QueryWrapper.create()
                                                .from(LarpPlotBranch.class)
                                                .eq(LarpPlotBranch::getScriptVersionId, versionId);
        return deleteByQuery(queryWrapper);
    }
}
