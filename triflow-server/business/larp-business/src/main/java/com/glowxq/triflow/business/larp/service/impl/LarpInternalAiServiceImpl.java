package com.glowxq.triflow.business.larp.service.impl;

import com.glowxq.triflow.business.larp.pojo.dto.ConsistencyCheckRequestDTO;
import com.glowxq.triflow.business.larp.pojo.dto.CreatorAiAssistRequestDTO;
import com.glowxq.triflow.business.larp.pojo.dto.MemoryUpsertRequestDTO;
import com.glowxq.triflow.business.larp.pojo.dto.NpcRespondRequestDTO;
import com.glowxq.triflow.business.larp.pojo.vo.AiAssistTaskVO;
import com.glowxq.triflow.business.larp.pojo.vo.ConsistencyCheckVO;
import com.glowxq.triflow.business.larp.pojo.vo.NpcResponseVO;
import com.glowxq.triflow.business.larp.service.LarpInternalAiService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;

@Service
public class LarpInternalAiServiceImpl implements LarpInternalAiService {

    @Override
    public AiAssistTaskVO creatorAssist(CreatorAiAssistRequestDTO dto) {
        AiAssistTaskVO vo = new AiAssistTaskVO();
        vo.setTaskId(1L);
        vo.setStatus("PENDING");
        vo.setPreviewText("Skeleton creator assist response.");
        return vo;
    }

    @Override
    public NpcResponseVO npcRespond(NpcRespondRequestDTO dto) {
        NpcResponseVO vo = new NpcResponseVO();
        String input = dto.getUserInput() == null ? "" : dto.getUserInput().trim();
        String normalizedInput = input.toLowerCase(Locale.ROOT);
        boolean investigateToken = input.contains("木牌")
                || input.contains("血")
                || input.contains("更夫")
                || input.contains("账房")
                || normalizedInput.contains("inspect");

        String replyText = investigateToken
                ? "昨夜三更后，账房门角确有血迹木牌跌落，我亲眼看见更夫去过那边。"
                : "今夜风声太紧，我只能依照你眼前的线索谨慎回答。";

        NpcResponseVO.NpcReply npcReply = new NpcResponseVO.NpcReply();
        npcReply.setNpcRoleId(dto.getRoleId() == null ? 3001L : dto.getRoleId());
        npcReply.setRoleName("更夫");
        npcReply.setReplyText(replyText);

        NpcResponseVO.MemoryWrite memoryWrite = new NpcResponseVO.MemoryWrite();
        memoryWrite.setMemoryType(investigateToken ? "CLUE_MEMORY" : "ROLE_MEMORY");
        memoryWrite.setSummary(investigateToken
                ? "血迹木牌与更夫口供形成关联。"
                : "更夫保持谨慎态度，只愿在现有证据范围内回答。");

        NpcResponseVO.SceneAction sceneAction = new NpcResponseVO.SceneAction();
        sceneAction.setActionType(investigateToken ? "FOCUS_NPC" : "HOLD_STAGE");
        sceneAction.setActionLabel(investigateToken
                ? "更夫压低声音，示意你去看账房门角。"
                : "更夫没有离开岗位，仍在观察你的反应。");

        vo.setRequestId("npc-" + dto.getSessionId() + "-" + System.nanoTime());
        vo.setAccepted(Boolean.TRUE);
        vo.setResponseMode("TEXT");
        vo.setReplyText(replyText);
        vo.setNextNodeId(investigateToken ? 2L : 1L);
        vo.setNpcReplies(List.of(npcReply));
        vo.setSceneAction(sceneAction);
        vo.setMemoryWrites(List.of(memoryWrite));
        vo.setSettlementReady(Boolean.FALSE);
        return vo;
    }

    @Override
    public boolean upsertMemory(MemoryUpsertRequestDTO dto) {
        return true;
    }

    @Override
    public ConsistencyCheckVO checkConsistency(ConsistencyCheckRequestDTO dto) {
        ConsistencyCheckVO vo = new ConsistencyCheckVO();
        vo.setPassed(Boolean.TRUE);
        vo.setWarnings(List.of());
        return vo;
    }
}
