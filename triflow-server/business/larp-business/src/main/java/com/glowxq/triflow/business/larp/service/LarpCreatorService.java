package com.glowxq.triflow.business.larp.service;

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
import com.mybatisflex.core.paginate.Page;

import java.util.List;

public interface LarpCreatorService {

    Page<ScriptCardVO> pageMyScripts(ScriptQueryDTO query);

    Long createScript(ScriptCreateDTO dto);

    boolean updateScript(Long scriptId, ScriptUpdateDTO dto);

    ScriptDetailVO getScriptDetail(Long scriptId);

    Long createVersion(Long scriptId, ScriptVersionCreateDTO dto);

    boolean saveRoles(Long versionId, List<ScriptRoleSaveDTO> dtos);

    boolean savePlotGraph(Long versionId, PlotGraphSaveDTO dto);

    boolean saveClues(Long versionId, List<PlotClueSaveDTO> dtos);

    AiAssistTaskVO createAiAssistTask(AiAssistTaskCreateDTO dto);

    boolean submitRelease(Long versionId, ScriptReleaseDTO dto);
}
