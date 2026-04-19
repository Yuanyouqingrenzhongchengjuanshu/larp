package com.glowxq.triflow.business.larp.mapper;

import com.glowxq.triflow.business.larp.entity.LarpPlotNode;
import com.mybatisflex.core.BaseMapper;
import com.mybatisflex.core.query.QueryWrapper;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface LarpPlotNodeMapper extends BaseMapper<LarpPlotNode> {

    default List<LarpPlotNode> selectByVersionId(Long versionId) {
        QueryWrapper queryWrapper = QueryWrapper.create()
                                                .from(LarpPlotNode.class)
                                                .eq(LarpPlotNode::getScriptVersionId, versionId)
                                                .orderBy(LarpPlotNode::getStageOrder, true)
                                                .orderBy(LarpPlotNode::getId, true);
        return selectListByQuery(queryWrapper);
    }

    default long countByVersionId(Long versionId) {
        QueryWrapper queryWrapper = QueryWrapper.create()
                                                .from(LarpPlotNode.class)
                                                .eq(LarpPlotNode::getScriptVersionId, versionId);
        return selectCountByQuery(queryWrapper);
    }

    default int deleteByVersionId(Long versionId) {
        QueryWrapper queryWrapper = QueryWrapper.create()
                                                .from(LarpPlotNode.class)
                                                .eq(LarpPlotNode::getScriptVersionId, versionId);
        return deleteByQuery(queryWrapper);
    }
}
