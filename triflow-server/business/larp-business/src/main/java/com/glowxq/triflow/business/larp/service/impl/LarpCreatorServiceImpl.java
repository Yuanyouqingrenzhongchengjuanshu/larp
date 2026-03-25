package com.glowxq.triflow.business.larp.service.impl;

import com.glowxq.common.core.common.entity.PageQuery;
import com.glowxq.triflow.business.larp.pojo.dto.AiAssistTaskCreateDTO;
import com.glowxq.triflow.business.larp.pojo.dto.PlotClueSaveDTO;
import com.glowxq.triflow.business.larp.pojo.dto.PlotGraphSaveDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptCreateDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptQueryDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptReleaseDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptRoleSaveDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptUpdateDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptVersionCreateDTO;
import com.glowxq.triflow.business.larp.pojo.vo.AiAssistTaskVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptCardVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptDetailVO;
import com.glowxq.triflow.business.larp.service.LarpCreatorService;
import com.mybatisflex.core.paginate.Page;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class LarpCreatorServiceImpl implements LarpCreatorService {

    @Override
    public Page<ScriptCardVO> pageMyScripts(ScriptQueryDTO query) {
        return emptyPage(query);
    }

    @Override
    public Long createScript(ScriptCreateDTO dto) {
        return 1L;
    }

    @Override
    public boolean updateScript(Long scriptId, ScriptUpdateDTO dto) {
        return true;
    }

    @Override
    public ScriptDetailVO getScriptDetail(Long scriptId) {
        ScriptDetailVO vo = new ScriptDetailVO();
        vo.setId(scriptId);
        vo.setTitle("TODO_SCRIPT");
        vo.setTheme("GUOFENG");
        vo.setStatus(0);
        vo.setPublishStatus("DRAFT");
        vo.setCurrentVersionId(1L);
        return vo;
    }

    @Override
    public Long createVersion(Long scriptId, ScriptVersionCreateDTO dto) {
        return 1L;
    }

    @Override
    public boolean saveRoles(Long versionId, List<ScriptRoleSaveDTO> dtos) {
        return true;
    }

    @Override
    public boolean savePlotGraph(Long versionId, PlotGraphSaveDTO dto) {
        return true;
    }

    @Override
    public boolean saveClues(Long versionId, List<PlotClueSaveDTO> dtos) {
        return true;
    }

    @Override
    public AiAssistTaskVO createAiAssistTask(AiAssistTaskCreateDTO dto) {
        AiAssistTaskVO vo = new AiAssistTaskVO();
        vo.setTaskId(1L);
        vo.setStatus("PENDING");
        vo.setPreviewText("Skeleton ai assist task.");
        return vo;
    }

    @Override
    public boolean submitRelease(Long versionId, ScriptReleaseDTO dto) {
        return true;
    }

    private <T> Page<T> emptyPage(PageQuery query) {
        long pageNum = query == null ? 1L : query.getPageNum();
        long pageSize = query == null ? 10L : query.getPageSize();
        return new Page<>(List.of(), pageNum, pageSize, 0L);
    }
}
