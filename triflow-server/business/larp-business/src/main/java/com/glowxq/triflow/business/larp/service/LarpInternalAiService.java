package com.glowxq.triflow.business.larp.service;

import com.glowxq.triflow.business.larp.pojo.dto.ConsistencyCheckRequestDTO;
import com.glowxq.triflow.business.larp.pojo.dto.CreatorAiAssistRequestDTO;
import com.glowxq.triflow.business.larp.pojo.dto.MemoryUpsertRequestDTO;
import com.glowxq.triflow.business.larp.pojo.dto.NpcRespondRequestDTO;
import com.glowxq.triflow.business.larp.pojo.vo.AiAssistTaskVO;
import com.glowxq.triflow.business.larp.pojo.vo.ConsistencyCheckVO;
import com.glowxq.triflow.business.larp.pojo.vo.NpcResponseVO;

public interface LarpInternalAiService {

    AiAssistTaskVO creatorAssist(CreatorAiAssistRequestDTO dto);

    NpcResponseVO npcRespond(NpcRespondRequestDTO dto);

    boolean upsertMemory(MemoryUpsertRequestDTO dto);

    ConsistencyCheckVO checkConsistency(ConsistencyCheckRequestDTO dto);
}
