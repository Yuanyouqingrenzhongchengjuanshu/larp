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
        assertTrue(service.createAiAssistTask(new AiAssistTaskCreateDTO()).getTaskId() > 0);
    }
}
