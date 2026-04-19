package com.glowxq.triflow.business.larp.mapper;

import com.glowxq.triflow.business.larp.entity.LarpScriptRole;
import com.mybatisflex.core.BaseMapper;
import com.mybatisflex.core.query.QueryWrapper;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface LarpScriptRoleMapper extends BaseMapper<LarpScriptRole> {

    default List<LarpScriptRole> selectByVersionId(Long versionId) {
        QueryWrapper queryWrapper = QueryWrapper.create()
                                                .from(LarpScriptRole.class)
                                                .eq(LarpScriptRole::getScriptVersionId, versionId)
                                                .orderBy(LarpScriptRole::getId, true);
        return selectListByQuery(queryWrapper);
    }

    default long countByVersionId(Long versionId) {
        QueryWrapper queryWrapper = QueryWrapper.create()
                                                .from(LarpScriptRole.class)
                                                .eq(LarpScriptRole::getScriptVersionId, versionId);
        return selectCountByQuery(queryWrapper);
    }

    default int deleteByVersionId(Long versionId) {
        QueryWrapper queryWrapper = QueryWrapper.create()
                                                .from(LarpScriptRole.class)
                                                .eq(LarpScriptRole::getScriptVersionId, versionId);
        return deleteByQuery(queryWrapper);
    }
}
