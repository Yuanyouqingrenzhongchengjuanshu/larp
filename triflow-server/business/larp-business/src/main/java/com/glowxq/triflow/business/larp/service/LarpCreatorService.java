package com.glowxq.triflow.business.larp.service;

import com.glowxq.triflow.business.larp.pojo.dto.AiAssistTaskCreateDTO;
import com.glowxq.triflow.business.larp.pojo.dto.PlotClueBatchSaveDTO;
import com.glowxq.triflow.business.larp.pojo.dto.PlotGraphSaveDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptCreateDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptQueryDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptReleaseDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptRoleBatchSaveDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptUpdateDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptVersionCreateDTO;
import com.glowxq.triflow.business.larp.pojo.vo.AiAssistTaskVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptCardVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptCreateResultVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptDetailVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptReleaseResultVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptVersionWorkspaceVO;
import com.mybatisflex.core.paginate.Page;

public interface LarpCreatorService {

    Page<ScriptCardVO> pageMyScripts(ScriptQueryDTO query);

    ScriptCreateResultVO createScript(ScriptCreateDTO dto);

    boolean updateScript(Long scriptId, ScriptUpdateDTO dto);

    ScriptDetailVO getScriptDetail(Long scriptId);

    ScriptVersionWorkspaceVO getVersionWorkspace(Long versionId);

    Long createVersion(Long scriptId, ScriptVersionCreateDTO dto);

    boolean saveRoles(Long versionId, ScriptRoleBatchSaveDTO dto);

    boolean savePlotGraph(Long versionId, PlotGraphSaveDTO dto);

    boolean saveClues(Long versionId, PlotClueBatchSaveDTO dto);

    AiAssistTaskVO createAiAssistTask(AiAssistTaskCreateDTO dto);

    ScriptReleaseResultVO submitRelease(Long versionId, ScriptReleaseDTO dto);
}
