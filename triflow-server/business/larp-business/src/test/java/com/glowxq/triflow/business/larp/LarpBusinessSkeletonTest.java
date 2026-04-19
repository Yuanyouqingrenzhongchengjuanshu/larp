package com.glowxq.triflow.business.larp;

import com.glowxq.triflow.business.larp.pojo.dto.AiAssistTaskCreateDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptQueryDTO;
import com.glowxq.triflow.business.larp.service.impl.LarpCreatorServiceImpl;
import com.glowxq.triflow.business.larp.service.impl.LarpPlayerServiceImpl;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LarpBusinessSkeletonTest {

    @Test
    void playerSkeletonShouldReturnEmptyScriptPage() {
        LarpPlayerServiceImpl service = new LarpPlayerServiceImpl();
        assertNotNull(service.pageScripts(new ScriptQueryDTO()));
    }

    @Test
    void creatorSkeletonShouldReturnPendingAiTask() {
        LarpCreatorServiceImpl service = new LarpCreatorServiceImpl();
        AiAssistTaskCreateDTO dto = new AiAssistTaskCreateDTO();
        dto.setScriptId(1001L);
        dto.setWorldType("架空国风");
        dto.setInstruction("生成一段开场白");
        assertTrue(service.createAiAssistTask(dto).getTaskId() > 0);
    }
}
