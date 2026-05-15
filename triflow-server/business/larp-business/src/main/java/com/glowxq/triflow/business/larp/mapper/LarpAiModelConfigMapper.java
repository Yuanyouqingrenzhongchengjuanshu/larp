package com.glowxq.triflow.business.larp.mapper;

import com.glowxq.triflow.business.larp.entity.LarpAiModelConfig;
import com.mybatisflex.core.BaseMapper;
import com.mybatisflex.core.query.QueryWrapper;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * 用户 AI 模型配置 Mapper
 *
 * @author glowxq
 * @since 2026-05-12
 */
@Mapper
public interface LarpAiModelConfigMapper extends BaseMapper<LarpAiModelConfig> {

    /**
     * 查询当前用户的模型配置。
     *
     * @param userId 用户ID
     * @return 模型配置列表
     */
    default List<LarpAiModelConfig> selectByUserId(Long userId) {
        QueryWrapper queryWrapper = QueryWrapper.create()
                                                .from(LarpAiModelConfig.class)
                                                .eq(LarpAiModelConfig::getUserId, userId, userId != null)
                                                .eq(LarpAiModelConfig::getDeleted, 0)
                                                .orderBy(LarpAiModelConfig::getDefaultFlag, false)
                                                .orderBy(LarpAiModelConfig::getUpdateTime, false);
        return selectListByQuery(queryWrapper);
    }

    /**
     * 查询当前用户拥有的指定配置。
     *
     * @param id     配置ID
     * @param userId 用户ID
     * @return 模型配置
     */
    default LarpAiModelConfig selectByIdAndUserId(Long id, Long userId) {
        QueryWrapper queryWrapper = QueryWrapper.create()
                                                .from(LarpAiModelConfig.class)
                                                .eq(LarpAiModelConfig::getId, id, id != null)
                                                .eq(LarpAiModelConfig::getUserId, userId, userId != null)
                                                .eq(LarpAiModelConfig::getDeleted, 0);
        return selectOneByQuery(queryWrapper);
    }

    /**
     * 查询当前用户默认模型配置。
     *
     * @param userId 用户ID
     * @return 默认模型配置
     */
    default LarpAiModelConfig selectDefaultByUserId(Long userId) {
        QueryWrapper queryWrapper = QueryWrapper.create()
                                                .from(LarpAiModelConfig.class)
                                                .eq(LarpAiModelConfig::getUserId, userId, userId != null)
                                                .eq(LarpAiModelConfig::getDefaultFlag, true)
                                                .eq(LarpAiModelConfig::getEnabled, true)
                                                .eq(LarpAiModelConfig::getDeleted, 0)
                                                .orderBy(LarpAiModelConfig::getUpdateTime, false);
        return selectOneByQuery(queryWrapper);
    }
}
