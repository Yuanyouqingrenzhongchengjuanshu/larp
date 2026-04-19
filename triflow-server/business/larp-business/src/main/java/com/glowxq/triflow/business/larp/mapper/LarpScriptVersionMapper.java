package com.glowxq.triflow.business.larp.mapper;

import com.glowxq.triflow.business.larp.entity.LarpScriptVersion;
import com.mybatisflex.core.BaseMapper;
import com.mybatisflex.core.query.QueryWrapper;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface LarpScriptVersionMapper extends BaseMapper<LarpScriptVersion> {

    default List<LarpScriptVersion> selectByScriptId(Long scriptId) {
        QueryWrapper queryWrapper = QueryWrapper.create()
                                                .from(LarpScriptVersion.class)
                                                .eq(LarpScriptVersion::getScriptId, scriptId)
                                                .orderBy(LarpScriptVersion::getVersionNo, false);
        return selectListByQuery(queryWrapper);
    }
}
