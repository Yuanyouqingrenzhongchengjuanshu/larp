package com.glowxq.triflow.business.larp.mapper;

import com.glowxq.triflow.business.larp.entity.LarpScript;
import com.mybatisflex.core.BaseMapper;
import com.mybatisflex.core.query.QueryWrapper;
import org.apache.commons.lang3.StringUtils;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface LarpScriptMapper extends BaseMapper<LarpScript> {

    default List<LarpScript> selectByKeyword(String keyword) {
        if (StringUtils.isBlank(keyword)) {
            QueryWrapper queryWrapper = QueryWrapper.create()
                                                    .from(LarpScript.class)
                                                    .orderBy(LarpScript::getUpdateTime, false);
            return selectListByQuery(queryWrapper);
        }

        List<LarpScript> matchedByTitle = selectListByQuery(
                QueryWrapper.create()
                            .from(LarpScript.class)
                            .like(LarpScript::getTitle, keyword)
                            .orderBy(LarpScript::getUpdateTime, false)
        );
        List<LarpScript> matchedByTheme = selectListByQuery(
                QueryWrapper.create()
                            .from(LarpScript.class)
                            .like(LarpScript::getTheme, keyword)
                            .orderBy(LarpScript::getUpdateTime, false)
        );

        List<LarpScript> merged = new java.util.ArrayList<>(matchedByTitle);
        for (LarpScript script : matchedByTheme) {
            boolean exists = merged.stream().anyMatch(item -> item.getId() != null && item.getId().equals(script.getId()));
            if (!exists) {
                merged.add(script);
            }
        }
        merged.sort((left, right) -> {
            if (left.getUpdateTime() == null && right.getUpdateTime() == null) {
                return 0;
            }
            if (left.getUpdateTime() == null) {
                return 1;
            }
            if (right.getUpdateTime() == null) {
                return -1;
            }
            return right.getUpdateTime().compareTo(left.getUpdateTime());
        });
        return merged;
    }

    default List<LarpScript> selectByKeywordAndPublishStatus(String keyword, String publishStatus) {
        boolean hasKeyword = !StringUtils.isBlank(keyword);
        boolean hasPublishStatus = !StringUtils.isBlank(publishStatus);
        QueryWrapper q = QueryWrapper.create().from(LarpScript.class);
        q.and(wrapper -> {
            if (hasKeyword) {
                wrapper.like(LarpScript::getTitle, keyword)
                       .or(LarpScript::getTheme).like(keyword);
            }
        }, hasKeyword || hasPublishStatus);
        q.eq(LarpScript::getPublishStatus, publishStatus, hasPublishStatus);
        q.orderBy(LarpScript::getUpdateTime, false);
        return selectListByQuery(q);
    }
}
