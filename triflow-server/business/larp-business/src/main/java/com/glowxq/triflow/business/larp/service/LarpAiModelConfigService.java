package com.glowxq.triflow.business.larp.service;

import com.glowxq.triflow.business.larp.pojo.dto.AiModelConfigSaveDTO;
import com.glowxq.triflow.business.larp.pojo.vo.AiModelConfigVO;

import java.util.List;
import java.util.Map;

/**
 * 用户 AI 模型配置服务
 *
 * @author glowxq
 * @since 2026-05-12
 */
public interface LarpAiModelConfigService {

    /**
     * 查询当前用户的模型配置。
     *
     * @return 模型配置列表
     */
    List<AiModelConfigVO> listMine();

    /**
     * 保存当前用户的模型配置。
     *
     * @param dto 保存参数
     * @return 保存后的模型配置
     */
    AiModelConfigVO saveMine(AiModelConfigSaveDTO dto);

    /**
     * 删除当前用户的模型配置。
     *
     * @param id 配置ID
     */
    void deleteMine(Long id);

    /**
     * 设置当前用户的默认模型配置。
     *
     * @param id 配置ID
     */
    void setDefaultMine(Long id);

    /**
     * 清除当前用户默认模型，后续使用系统内置模型。
     */
    void clearDefaultMine();

    /**
     * 解析当前请求应使用的运行时模型配置。
     *
     * @param modelConfigId 前端选择的模型配置ID，可为空
     * @return 可转发给 AI 服务的配置；为空表示使用系统内置模型
     */
    Map<String, Object> resolveRuntimeModelConfig(Long modelConfigId);
}
