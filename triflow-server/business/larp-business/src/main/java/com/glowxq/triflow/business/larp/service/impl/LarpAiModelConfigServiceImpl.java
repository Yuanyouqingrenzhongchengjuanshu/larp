package com.glowxq.triflow.business.larp.service.impl;

import com.glowxq.common.core.common.enums.ErrorCodeEnum;
import com.glowxq.common.core.common.exception.common.BusinessException;
import com.glowxq.common.core.common.exception.common.ClientException;
import com.glowxq.common.security.core.util.LoginUtils;
import com.glowxq.triflow.business.larp.entity.LarpAiModelConfig;
import com.glowxq.triflow.business.larp.mapper.LarpAiModelConfigMapper;
import com.glowxq.triflow.business.larp.pojo.dto.AiModelConfigSaveDTO;
import com.glowxq.triflow.business.larp.pojo.vo.AiModelConfigVO;
import com.glowxq.triflow.business.larp.service.LarpAiModelConfigService;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 用户 AI 模型配置服务实现
 *
 * @author glowxq
 * @since 2026-05-12
 */
@Service
@RequiredArgsConstructor
public class LarpAiModelConfigServiceImpl implements LarpAiModelConfigService {

    private final LarpAiModelConfigMapper modelConfigMapper;

    @Override
    public List<AiModelConfigVO> listMine() {
        Long userId = requireCurrentUserId();
        return modelConfigMapper.selectByUserId(userId).stream()
                .map(this::toVO)
                .toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AiModelConfigVO saveMine(AiModelConfigSaveDTO dto) {
        Long userId = requireCurrentUserId();
        LocalDateTime now = LocalDateTime.now();
        LarpAiModelConfig config;
        if (dto.getId() == null) {
            if (StringUtils.isBlank(dto.getApiKey())) {
                throw new BusinessException("API Key 不能为空");
            }
            config = new LarpAiModelConfig();
            config.setUserId(userId);
            config.setCreateBy(userId);
            config.setCreateTime(now);
            config.setDeleted(0);
        } else {
            config = requireOwnedConfig(dto.getId(), userId);
            if (StringUtils.isNotBlank(dto.getApiKey())) {
                config.setApiKey(dto.getApiKey().trim());
            }
        }

        config.setDisplayName(dto.getDisplayName().trim());
        config.setProvider(dto.getProvider().trim());
        config.setBaseUrl(dto.getBaseUrl().trim());
        if (dto.getId() == null) {
            config.setApiKey(dto.getApiKey().trim());
        }
        config.setModelName(dto.getModelName().trim());
        config.setTemperature(dto.getTemperature() == null ? 0.2D : dto.getTemperature());
        config.setTimeoutSeconds(dto.getTimeoutSeconds() == null ? 60 : dto.getTimeoutSeconds());
        config.setEnabled(dto.getEnabled() == null || Boolean.TRUE.equals(dto.getEnabled()));
        config.setDefaultFlag(Boolean.TRUE.equals(dto.getIsDefault()));
        config.setUpdateBy(userId);
        config.setUpdateTime(now);

        if (Boolean.TRUE.equals(config.getDefaultFlag())) {
            clearDefaultForUser(userId, config.getId());
        }

        if (config.getId() == null) {
            modelConfigMapper.insert(config);
        } else {
            modelConfigMapper.update(config);
        }

        return toVO(config);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteMine(Long id) {
        Long userId = requireCurrentUserId();
        LarpAiModelConfig config = requireOwnedConfig(id, userId);
        config.setDeleted(1);
        config.setUpdateBy(userId);
        config.setUpdateTime(LocalDateTime.now());
        modelConfigMapper.update(config);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void setDefaultMine(Long id) {
        Long userId = requireCurrentUserId();
        LarpAiModelConfig config = requireOwnedConfig(id, userId);
        if (!Boolean.TRUE.equals(config.getEnabled())) {
            throw new BusinessException("已停用的模型配置不能设为默认");
        }
        clearDefaultForUser(userId, id);
        config.setDefaultFlag(true);
        config.setUpdateBy(userId);
        config.setUpdateTime(LocalDateTime.now());
        modelConfigMapper.update(config);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void clearDefaultMine() {
        clearDefaultForUser(requireCurrentUserId(), null);
    }

    @Override
    public Map<String, Object> resolveRuntimeModelConfig(Long modelConfigId) {
        Long userId = requireCurrentUserId();
        LarpAiModelConfig config = modelConfigId == null
                ? modelConfigMapper.selectDefaultByUserId(userId)
                : modelConfigMapper.selectByIdAndUserId(modelConfigId, userId);
        if (config == null || !Boolean.TRUE.equals(config.getEnabled())) {
            return Map.of();
        }
        return toRuntimePayload(config);
    }

    private LarpAiModelConfig requireOwnedConfig(Long id, Long userId) {
        LarpAiModelConfig config = modelConfigMapper.selectByIdAndUserId(id, userId);
        if (config == null) {
            throw new BusinessException("模型配置不存在或无权访问");
        }
        return config;
    }

    private Long requireCurrentUserId() {
        Long userId = LoginUtils.getUserId();
        if (userId == null) {
            throw new ClientException(ErrorCodeEnum.NOT_LOGIN, "请先登录后再配置 AI 模型。");
        }
        return userId;
    }

    private void clearDefaultForUser(Long userId, Long excludeId) {
        for (LarpAiModelConfig item : modelConfigMapper.selectByUserId(userId)) {
            if (excludeId != null && excludeId.equals(item.getId())) {
                continue;
            }
            if (Boolean.TRUE.equals(item.getDefaultFlag())) {
                item.setDefaultFlag(false);
                item.setUpdateBy(userId);
                item.setUpdateTime(LocalDateTime.now());
                modelConfigMapper.update(item);
            }
        }
    }

    private AiModelConfigVO toVO(LarpAiModelConfig config) {
        AiModelConfigVO vo = new AiModelConfigVO();
        vo.setId(config.getId());
        vo.setDisplayName(config.getDisplayName());
        vo.setProvider(config.getProvider());
        vo.setBaseUrl(config.getBaseUrl());
        vo.setApiKeyMasked(maskApiKey(config.getApiKey()));
        vo.setModelName(config.getModelName());
        vo.setTemperature(config.getTemperature());
        vo.setTimeoutSeconds(config.getTimeoutSeconds());
        vo.setEnabled(config.getEnabled());
        vo.setIsDefault(config.getDefaultFlag());
        vo.setCreateTime(config.getCreateTime());
        vo.setUpdateTime(config.getUpdateTime());
        return vo;
    }

    private Map<String, Object> toRuntimePayload(LarpAiModelConfig config) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("provider", config.getProvider());
        payload.put("baseUrl", config.getBaseUrl());
        payload.put("apiKey", config.getApiKey());
        payload.put("modelName", config.getModelName());
        payload.put("temperature", config.getTemperature());
        payload.put("timeoutSeconds", config.getTimeoutSeconds());
        return payload;
    }

    private String maskApiKey(String apiKey) {
        if (StringUtils.isBlank(apiKey)) {
            return "";
        }
        String trimmed = apiKey.trim();
        if (trimmed.length() <= 8) {
            return "******";
        }
        return trimmed.substring(0, 4) + "******" + trimmed.substring(trimmed.length() - 4);
    }
}
