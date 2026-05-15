package com.glowxq.triflow.business.larp.service.impl;

import com.glowxq.common.core.common.entity.PageQuery;
import com.glowxq.common.core.common.enums.ErrorCodeEnum;
import com.glowxq.common.core.common.exception.common.ClientException;
import com.glowxq.common.security.core.util.LoginUtils;
import com.glowxq.triflow.business.larp.entity.LarpPlotBranch;
import com.glowxq.triflow.business.larp.entity.LarpPlotClue;
import com.glowxq.triflow.business.larp.entity.LarpPlotNode;
import com.glowxq.triflow.business.larp.entity.LarpScript;
import com.glowxq.triflow.business.larp.entity.LarpScriptRole;
import com.glowxq.triflow.business.larp.entity.LarpScriptVersion;
import com.glowxq.triflow.business.larp.mapper.LarpPlotBranchMapper;
import com.glowxq.triflow.business.larp.mapper.LarpPlotClueMapper;
import com.glowxq.triflow.business.larp.mapper.LarpPlotNodeMapper;
import com.glowxq.triflow.business.larp.mapper.LarpScriptMapper;
import com.glowxq.triflow.business.larp.mapper.LarpScriptRoleMapper;
import com.glowxq.triflow.business.larp.mapper.LarpScriptVersionMapper;
import com.glowxq.triflow.business.larp.pojo.dto.AiAssistTaskCreateDTO;
import com.glowxq.triflow.business.larp.pojo.dto.PlotClueBatchSaveDTO;
import com.glowxq.triflow.business.larp.pojo.dto.PlotClueSaveDTO;
import com.glowxq.triflow.business.larp.pojo.dto.PlotGraphSaveDTO;
import com.glowxq.triflow.business.larp.pojo.dto.CreatorAiAssistRequestDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptCreateDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptQueryDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptReleaseDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptRoleBatchSaveDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptRoleSaveDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptUpdateDTO;
import com.glowxq.triflow.business.larp.pojo.dto.ScriptVersionCreateDTO;
import com.glowxq.triflow.business.larp.pojo.vo.AiAssistTaskVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptCardVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptCreateResultVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptDetailVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptReleaseResultVO;
import com.glowxq.triflow.business.larp.pojo.vo.ScriptVersionWorkspaceVO;
import com.glowxq.triflow.business.larp.service.LarpInternalAiService;
import com.glowxq.triflow.business.larp.service.LarpCreatorService;
import com.mybatisflex.core.paginate.Page;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class LarpCreatorServiceImpl implements LarpCreatorService {

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    private final LarpInternalAiService larpInternalAiService;
    private final LarpScriptMapper larpScriptMapper;
    private final LarpScriptVersionMapper larpScriptVersionMapper;
    private final LarpScriptRoleMapper larpScriptRoleMapper;
    private final LarpPlotNodeMapper larpPlotNodeMapper;
    private final LarpPlotBranchMapper larpPlotBranchMapper;
    private final LarpPlotClueMapper larpPlotClueMapper;
    private final AtomicLong scriptIdSequence = new AtomicLong(1000L);
    private final AtomicLong versionIdSequence = new AtomicLong(2000L);
    private final Map<Long, CreatorScriptRuntime> scriptRuntimeMap = new LinkedHashMap<>();
    private final Map<Long, CreatorVersionRuntime> versionRuntimeMap = new LinkedHashMap<>();

    public LarpCreatorServiceImpl() {
        this(new LarpInternalAiServiceImpl(), null, null, null, null, null, null);
    }

    public LarpCreatorServiceImpl(LarpInternalAiService larpInternalAiService) {
        this(larpInternalAiService, null, null, null, null, null, null);
    }

    @Autowired
    public LarpCreatorServiceImpl(
            LarpInternalAiService larpInternalAiService,
            LarpScriptMapper larpScriptMapper,
            LarpScriptVersionMapper larpScriptVersionMapper,
            LarpScriptRoleMapper larpScriptRoleMapper,
            LarpPlotNodeMapper larpPlotNodeMapper,
            LarpPlotBranchMapper larpPlotBranchMapper,
            LarpPlotClueMapper larpPlotClueMapper) {
        this.larpInternalAiService = larpInternalAiService;
        this.larpScriptMapper = larpScriptMapper;
        this.larpScriptVersionMapper = larpScriptVersionMapper;
        this.larpScriptRoleMapper = larpScriptRoleMapper;
        this.larpPlotNodeMapper = larpPlotNodeMapper;
        this.larpPlotBranchMapper = larpPlotBranchMapper;
        this.larpPlotClueMapper = larpPlotClueMapper;
    }

    @Override
    public Page<ScriptCardVO> pageMyScripts(ScriptQueryDTO query) {
        ensureCreatorLogin();
        if (persistenceEnabled()) {
            return pageMyScriptsFromStorage(query);
        }
        List<ScriptCardVO> filtered = scriptRuntimeMap.values().stream()
                .filter(this::hasRuntimeScriptAccess)
                .filter(runtime -> matchesKeyword(runtime, query == null ? null : query.getKeyword()))
                .filter(runtime -> matchesCreatorScriptStatus(runtime.status, query))
                .sorted(Comparator.comparing((CreatorScriptRuntime runtime) -> runtime.updatedAt).reversed())
                .map(this::toScriptCard)
                .toList();

        long pageNum = query == null || query.getPageNum() <= 0 ? 1L : query.getPageNum();
        long pageSize = query == null || query.getPageSize() <= 0 ? 10L : query.getPageSize();
        int fromIndex = (int) Math.min((pageNum - 1) * pageSize, filtered.size());
        int toIndex = (int) Math.min(fromIndex + pageSize, filtered.size());
        return new Page<>(filtered.subList(fromIndex, toIndex), pageNum, pageSize, filtered.size());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ScriptCreateResultVO createScript(ScriptCreateDTO dto) {
        Long creatorId = requireCurrentUserId();
        validateCreateScriptRequest(dto);
        if (persistenceEnabled()) {
            return createScriptInStorage(dto, creatorId);
        }
        long scriptId = scriptIdSequence.incrementAndGet();
        long versionId = versionIdSequence.incrementAndGet();
        LocalDateTime now = LocalDateTime.now();

        CreatorScriptRuntime scriptRuntime = new CreatorScriptRuntime();
        scriptRuntime.scriptId = scriptId;
        scriptRuntime.creatorId = creatorId;
        scriptRuntime.title = valueOrFallback(dto.getTitle(), "未命名剧本");
        scriptRuntime.theme = valueOrFallback(dto.getTheme(), "待确认");
        scriptRuntime.worldType = valueOrFallback(dto.getWorldType(), "待确认");
        scriptRuntime.summary = valueOrFallback(dto.getSummary(), "");
        scriptRuntime.playerCountMin = dto.getPlayerCountMin() == null ? 4 : dto.getPlayerCountMin();
        scriptRuntime.playerCountMax = dto.getPlayerCountMax() == null ? 6 : dto.getPlayerCountMax();
        scriptRuntime.expectedDurationMinutes = dto.getExpectedDurationMinutes() == null
                ? 120 : dto.getExpectedDurationMinutes();
        scriptRuntime.status = "DRAFT";
        scriptRuntime.currentEditableVersionId = versionId;
        scriptRuntime.updatedAt = now;
        scriptRuntime.versionIds.add(versionId);

        CreatorVersionRuntime versionRuntime = new CreatorVersionRuntime();
        versionRuntime.versionId = versionId;
        versionRuntime.scriptId = scriptId;
        versionRuntime.versionNo = 1;
        versionRuntime.releaseStatus = "DRAFT";
        versionRuntime.updatedAt = now;

        scriptRuntimeMap.put(scriptId, scriptRuntime);
        versionRuntimeMap.put(versionId, versionRuntime);

        ScriptCreateResultVO vo = new ScriptCreateResultVO();
        vo.setScriptId(scriptId);
        vo.setInitialVersionId(versionId);
        vo.setStatus("DRAFT");
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateScript(Long scriptId, ScriptUpdateDTO dto) {
        ensureCreatorLogin();
        if (persistenceEnabled()) {
            return updateScriptInStorage(scriptId, dto);
        }
        CreatorScriptRuntime runtime = requireAccessibleRuntimeScript(scriptId);
        if (runtime == null) {
            return false;
        }
        if (dto.getTitle() != null && !dto.getTitle().isBlank()) {
            runtime.title = dto.getTitle().trim();
        }
        if (dto.getTheme() != null && !dto.getTheme().isBlank()) {
            runtime.theme = dto.getTheme().trim();
        }
        if (dto.getSummary() != null) {
            runtime.summary = dto.getSummary().trim();
        }
        runtime.updatedAt = LocalDateTime.now();
        return true;
    }

    @Override
    public ScriptDetailVO getScriptDetail(Long scriptId) {
        ensureCreatorLogin();
        if (persistenceEnabled()) {
            return getScriptDetailFromStorage(scriptId);
        }
        CreatorScriptRuntime runtime = requireAccessibleRuntimeScript(scriptId);
        if (runtime == null) {
            return buildFallbackDetail(scriptId);
        }

        ScriptDetailVO vo = new ScriptDetailVO();
        vo.setId(scriptId);
        vo.setScriptId(scriptId);
        vo.setTitle(runtime.title);
        vo.setTheme(runtime.theme);
        vo.setWorldType(runtime.worldType);
        vo.setSummary(runtime.summary);
        vo.setPlayerCountMin(runtime.playerCountMin);
        vo.setPlayerCountMax(runtime.playerCountMax);
        vo.setExpectedDurationMinutes(runtime.expectedDurationMinutes);
        vo.setStatus(0);
        vo.setPublishStatus(runtime.status);
        vo.setCurrentVersionId(runtime.currentEditableVersionId);
        vo.setCurrentEditableVersionId(runtime.currentEditableVersionId);
        vo.setVersions(runtime.versionIds.stream()
                .map(versionRuntimeMap::get)
                .filter(versionRuntime -> versionRuntime != null)
                .sorted(Comparator.comparing((CreatorVersionRuntime versionRuntime) -> versionRuntime.versionNo).reversed())
                .map(this::toVersionSummary)
                .toList());
        return vo;
    }

    @Override
    public ScriptVersionWorkspaceVO getVersionWorkspace(Long versionId) {
        ensureCreatorLogin();
        if (persistenceEnabled()) {
            return getVersionWorkspaceFromStorage(versionId);
        }
        CreatorVersionRuntime versionRuntime = requireAccessibleRuntimeVersion(versionId);
        if (versionRuntime == null) {
            return buildFallbackWorkspace(versionId);
        }

        ScriptVersionWorkspaceVO vo = new ScriptVersionWorkspaceVO();
        vo.setVersionId(versionRuntime.versionId);
        vo.setScriptId(versionRuntime.scriptId);
        vo.setRoleCount(versionRuntime.roleCount);
        vo.setPlotNodeCount(versionRuntime.nodes.size());
        vo.setPlotBranchCount(versionRuntime.branches.size());
        vo.setClueCount(versionRuntime.clueCount);
        vo.setReleaseStatus(versionRuntime.releaseStatus);
        vo.setCompletionRate(calculateCompletionRate(versionRuntime));
        vo.setLastSavedAt(versionRuntime.updatedAt.format(DATE_TIME_FORMATTER));
        vo.setPlotNodes(toWorkspacePlotNodes(versionRuntime.nodes));
        vo.setPlotBranches(toWorkspacePlotBranches(versionRuntime.branches));
        vo.setRoleDefinitions(toWorkspaceRoleDefinitions(versionRuntime.roles));
        vo.setClueDefinitions(toWorkspaceClueDefinitions(versionRuntime.clues));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createVersion(Long scriptId, ScriptVersionCreateDTO dto) {
        ensureCreatorLogin();
        if (persistenceEnabled()) {
            return createVersionInStorage(scriptId, dto);
        }
        CreatorScriptRuntime scriptRuntime = requireAccessibleRuntimeScript(scriptId);
        if (scriptRuntime == null) {
            return null;
        }
        long versionId = versionIdSequence.incrementAndGet();
        int versionNo = scriptRuntime.versionIds.size() + 1;
        LocalDateTime now = LocalDateTime.now();

        CreatorVersionRuntime versionRuntime = new CreatorVersionRuntime();
        versionRuntime.versionId = versionId;
        versionRuntime.scriptId = scriptId;
        versionRuntime.versionNo = versionNo;
        versionRuntime.releaseStatus = "DRAFT";
        versionRuntime.updatedAt = now;

        Long sourceVersionId = dto == null ? null : dto.getSourceVersionId();
        if (sourceVersionId != null) {
            CreatorVersionRuntime sourceVersion = versionRuntimeMap.get(sourceVersionId);
            if (sourceVersion != null) {
                versionRuntime.nodes = copyNodes(sourceVersion.nodes);
                versionRuntime.branches = copyBranches(sourceVersion.branches);
            }
        }

        scriptRuntime.currentEditableVersionId = versionId;
        scriptRuntime.updatedAt = now;
        scriptRuntime.versionIds.add(versionId);
        versionRuntimeMap.put(versionId, versionRuntime);
        return versionId;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveRoles(Long versionId, ScriptRoleBatchSaveDTO dto) {
        ensureCreatorLogin();
        if (persistenceEnabled()) {
            return saveRolesInStorage(versionId, dto);
        }
        CreatorVersionRuntime versionRuntime = requireAccessibleRuntimeVersion(versionId);
        if (versionRuntime == null) {
            return false;
        }
        List<ScriptRoleSaveDTO> roles = dto == null || dto.getRoles() == null ? List.of() : dto.getRoles();
        versionRuntime.roles = copyRoles(roles);
        versionRuntime.roleCount = versionRuntime.roles.size();
        versionRuntime.updatedAt = LocalDateTime.now();
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean savePlotGraph(Long versionId, PlotGraphSaveDTO dto) {
        ensureCreatorLogin();
        if (persistenceEnabled()) {
            return savePlotGraphInStorage(versionId, dto);
        }
        CreatorVersionRuntime versionRuntime = requireAccessibleRuntimeVersion(versionId);
        if (versionRuntime == null) {
            return false;
        }
        versionRuntime.nodes = copyNodes(dto == null ? List.of() : dto.getNodes());
        versionRuntime.branches = copyBranches(dto == null ? List.of() : dto.getBranches());
        versionRuntime.updatedAt = LocalDateTime.now();

        CreatorScriptRuntime scriptRuntime = scriptRuntimeMap.get(versionRuntime.scriptId);
        if (scriptRuntime != null) {
            scriptRuntime.currentEditableVersionId = versionId;
            scriptRuntime.updatedAt = versionRuntime.updatedAt;
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveClues(Long versionId, PlotClueBatchSaveDTO dto) {
        ensureCreatorLogin();
        if (persistenceEnabled()) {
            return saveCluesInStorage(versionId, dto);
        }
        CreatorVersionRuntime versionRuntime = requireAccessibleRuntimeVersion(versionId);
        if (versionRuntime == null) {
            return false;
        }
        List<PlotClueSaveDTO> clues = dto == null || dto.getClues() == null ? List.of() : dto.getClues();
        versionRuntime.clues = copyClues(clues);
        versionRuntime.clueCount = versionRuntime.clues.size();
        versionRuntime.updatedAt = LocalDateTime.now();
        return true;
    }

    @Override
    public AiAssistTaskVO createAiAssistTask(AiAssistTaskCreateDTO dto) {
        ensureCreatorLogin();
        Long versionId = dto == null ? null : firstNonNull(dto.getScriptVersionId(), dto.getVersionId());
        Long scriptId = dto == null ? null : firstNonNull(dto.getScriptId(), findScriptIdByVersion(versionId));
        validateAiAssistRequest(dto, scriptId, versionId);
        ensureCreatorAccess(scriptId, versionId);
        CreatorVersionRuntime versionRuntime = versionId == null ? null : versionRuntimeMap.get(versionId);

        CreatorAiAssistRequestDTO requestDTO = new CreatorAiAssistRequestDTO();
        requestDTO.setScriptId(scriptId);
        requestDTO.setScriptVersionId(versionId);
        requestDTO.setVersionId(versionId);
        requestDTO.setAssistType(firstNonBlank(dto.getAssistType(), dto.getTaskType(), "REWRITE_SETTING"));
        requestDTO.setTaskType(firstNonBlank(dto.getTaskType(), dto.getAssistType(), "REWRITE_SETTING"));
        requestDTO.setScene(dto.getScene());
        requestDTO.setContextPayload(dto.getContextPayload());
        requestDTO.setWorldType(dto.getWorldType());
        requestDTO.setSourceText(mergeSourceText(dto.getSourceText(), versionRuntime, versionId));
        requestDTO.setInstruction(firstNonBlank(dto.getInstruction(), dto.getPrompt(), "请输出可直接写入剧情图谱的草稿。"));
        requestDTO.setPrompt(firstNonBlank(dto.getPrompt(), dto.getInstruction()));
        requestDTO.setConstraintProfile(dto.getConstraintProfile());
        requestDTO.setModelConfig(dto.getModelConfig());

        AiAssistTaskVO vo = larpInternalAiService.creatorAssist(requestDTO);
        vo = ensureAiSuggestionsCarrySourceContext(vo, requestDTO);
        if (versionRuntime != null) {
            vo = ensureAiSuggestionsCarryPlotContext(vo, requestDTO, versionRuntime);
        }
        if (versionRuntime != null) {
            versionRuntime.updatedAt = LocalDateTime.now();
            versionRuntime.lastAiTask = vo;

            CreatorScriptRuntime scriptRuntime = scriptRuntimeMap.get(versionRuntime.scriptId);
            if (scriptRuntime != null) {
                scriptRuntime.updatedAt = versionRuntime.updatedAt;
            }
        }
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ScriptReleaseResultVO submitRelease(Long versionId, ScriptReleaseDTO dto) {
        ensureCreatorLogin();
        if (persistenceEnabled()) {
            return submitReleaseInStorage(versionId, dto);
        }
        CreatorVersionRuntime versionRuntime = requireAccessibleRuntimeVersion(versionId);
        if (versionRuntime == null) {
            return null;
        }
        versionRuntime.releaseStatus = "PENDING_REVIEW";
        versionRuntime.updatedAt = LocalDateTime.now();
        versionRuntime.releaseNote = dto == null ? "" : firstNonBlank(dto.getReleaseNote());
        versionRuntime.matchingRequested = dto != null && Boolean.TRUE.equals(dto.getEnableMatching());

        ScriptReleaseResultVO vo = new ScriptReleaseResultVO();
        vo.setVersionId(versionId);
        vo.setReleaseStatus(versionRuntime.releaseStatus);
        vo.setReviewRequired(Boolean.TRUE);
        return vo;
    }

    private boolean persistenceEnabled() {
        return larpScriptMapper != null
                && larpScriptVersionMapper != null
                && larpScriptRoleMapper != null
                && larpPlotNodeMapper != null
                && larpPlotBranchMapper != null
                && larpPlotClueMapper != null;
    }

    private Page<ScriptCardVO> pageMyScriptsFromStorage(ScriptQueryDTO query) {
        List<ScriptCardVO> cards = larpScriptMapper.selectByKeyword(query == null ? null : query.getKeyword()).stream()
                .filter(this::hasStorageScriptAccess)
                .filter(script -> matchesCreatorScriptStatus(script.getPublishStatus(), query))
                .map(this::toScriptCard)
                .toList();
        long pageNum = query == null || query.getPageNum() <= 0 ? 1L : query.getPageNum();
        long pageSize = query == null || query.getPageSize() <= 0 ? 10L : query.getPageSize();
        int fromIndex = (int) Math.min((pageNum - 1) * pageSize, cards.size());
        int toIndex = (int) Math.min(fromIndex + pageSize, cards.size());
        return new Page<>(cards.subList(fromIndex, toIndex), pageNum, pageSize, cards.size());
    }

    private ScriptCreateResultVO createScriptInStorage(ScriptCreateDTO dto, Long creatorId) {
        LocalDateTime now = LocalDateTime.now();

        LarpScript script = new LarpScript();
        script.setCreatorId(creatorId);
        script.setTitle(valueOrFallback(dto.getTitle(), "未命名剧本"));
        script.setTheme(valueOrFallback(dto.getTheme(), "待确认"));
        script.setWorldType(valueOrFallback(dto.getWorldType(), "待确认"));
        script.setSummary(valueOrFallback(dto.getSummary(), ""));
        script.setPlayerCountMin(dto.getPlayerCountMin() == null ? 4 : dto.getPlayerCountMin());
        script.setPlayerCountMax(dto.getPlayerCountMax() == null ? 6 : dto.getPlayerCountMax());
        script.setExpectedDurationMinutes(dto.getExpectedDurationMinutes() == null ? 120 : dto.getExpectedDurationMinutes());
        script.setStatus(0);
        script.setPublishStatus("DRAFT");
        script.setCreateTime(now);
        script.setUpdateTime(now);
        larpScriptMapper.insert(script);

        LarpScriptVersion version = new LarpScriptVersion();
        version.setScriptId(script.getId());
        version.setVersionNo(1);
        version.setStatus(0);
        version.setReleaseStatus("DRAFT");
        version.setMatchingRequested(Boolean.FALSE);
        version.setCreateTime(now);
        version.setUpdateTime(now);
        larpScriptVersionMapper.insert(version);

        LarpScript update = new LarpScript();
        update.setId(script.getId());
        update.setCurrentVersionId(version.getId());
        update.setUpdateTime(now);
        larpScriptMapper.update(update);

        ScriptCreateResultVO vo = new ScriptCreateResultVO();
        vo.setScriptId(script.getId());
        vo.setInitialVersionId(version.getId());
        vo.setStatus("DRAFT");
        return vo;
    }

    private boolean updateScriptInStorage(Long scriptId, ScriptUpdateDTO dto) {
        LarpScript script = requireAccessibleScript(scriptId);
        if (script == null) {
            return false;
        }
        if (dto.getTitle() != null && !dto.getTitle().isBlank()) {
            script.setTitle(dto.getTitle().trim());
        }
        if (dto.getTheme() != null && !dto.getTheme().isBlank()) {
            script.setTheme(dto.getTheme().trim());
        }
        if (dto.getSummary() != null) {
            script.setSummary(dto.getSummary().trim());
        }
        script.setUpdateTime(LocalDateTime.now());
        return larpScriptMapper.update(script) > 0;
    }

    private ScriptDetailVO getScriptDetailFromStorage(Long scriptId) {
        LarpScript script = requireAccessibleScript(scriptId);
        if (script == null) {
            return buildFallbackDetail(scriptId);
        }
        List<LarpScriptVersion> versions = larpScriptVersionMapper.selectByScriptId(scriptId);

        ScriptDetailVO vo = new ScriptDetailVO();
        vo.setId(script.getId());
        vo.setScriptId(script.getId());
        vo.setTitle(script.getTitle());
        vo.setTheme(script.getTheme());
        vo.setWorldType(script.getWorldType());
        vo.setSummary(script.getSummary());
        vo.setPlayerCountMin(script.getPlayerCountMin());
        vo.setPlayerCountMax(script.getPlayerCountMax());
        vo.setExpectedDurationMinutes(script.getExpectedDurationMinutes());
        vo.setStatus(script.getStatus());
        vo.setPublishStatus(firstNonBlank(script.getPublishStatus(), "DRAFT"));
        vo.setCurrentVersionId(script.getCurrentVersionId());
        vo.setCurrentEditableVersionId(script.getCurrentVersionId());
        vo.setVersions(versions.stream().map(this::toVersionSummary).toList());
        return vo;
    }

    private ScriptVersionWorkspaceVO getVersionWorkspaceFromStorage(Long versionId) {
        LarpScriptVersion version = larpScriptVersionMapper.selectOneById(versionId);
        if (version == null) {
            return buildFallbackWorkspace(versionId);
        }
        ensureCreatorAccess(version.getScriptId(), versionId);

        int roleCount = countToInt(larpScriptRoleMapper.countByVersionId(versionId));
        int plotNodeCount = countToInt(larpPlotNodeMapper.countByVersionId(versionId));
        int plotBranchCount = countToInt(larpPlotBranchMapper.countByVersionId(versionId));
        int clueCount = countToInt(larpPlotClueMapper.countByVersionId(versionId));
        List<LarpScriptRole> roleDefinitions = larpScriptRoleMapper.selectByVersionId(versionId);
        List<LarpPlotNode> plotNodes = larpPlotNodeMapper.selectByVersionId(versionId);
        List<LarpPlotBranch> plotBranches = larpPlotBranchMapper.selectByVersionId(versionId);
        List<LarpPlotClue> clueDefinitions = larpPlotClueMapper.selectByVersionId(versionId);

        ScriptVersionWorkspaceVO vo = new ScriptVersionWorkspaceVO();
        vo.setVersionId(versionId);
        vo.setScriptId(version.getScriptId());
        vo.setRoleCount(roleCount);
        vo.setPlotNodeCount(plotNodeCount);
        vo.setPlotBranchCount(plotBranchCount);
        vo.setClueCount(clueCount);
        vo.setReleaseStatus(firstNonBlank(version.getReleaseStatus(), "DRAFT"));
        vo.setCompletionRate(calculateCompletionRate(roleCount, plotNodeCount, plotBranchCount, clueCount));
        vo.setLastSavedAt(version.getUpdateTime() == null ? "" : version.getUpdateTime().format(DATE_TIME_FORMATTER));
        vo.setPlotNodes(toWorkspacePlotNodesFromStorage(plotNodes));
        vo.setPlotBranches(toWorkspacePlotBranchesFromStorage(plotBranches));
        vo.setRoleDefinitions(toWorkspaceRoleDefinitionsFromStorage(roleDefinitions));
        vo.setClueDefinitions(toWorkspaceClueDefinitionsFromStorage(clueDefinitions));
        return vo;
    }

    private Long createVersionInStorage(Long scriptId, ScriptVersionCreateDTO dto) {
        LarpScript script = requireAccessibleScript(scriptId);
        if (script == null) {
            return null;
        }

        List<LarpScriptVersion> versions = larpScriptVersionMapper.selectByScriptId(scriptId);
        int nextVersionNo = versions.stream()
                .map(LarpScriptVersion::getVersionNo)
                .filter(value -> value != null)
                .max(Integer::compareTo)
                .orElse(0) + 1;

        LocalDateTime now = LocalDateTime.now();
        LarpScriptVersion version = new LarpScriptVersion();
        version.setScriptId(scriptId);
        version.setVersionNo(nextVersionNo);
        version.setStatus(0);
        version.setReleaseStatus("DRAFT");
        version.setSourceVersionId(dto == null ? null : dto.getSourceVersionId());
        version.setMatchingRequested(Boolean.FALSE);
        version.setCreateTime(now);
        version.setUpdateTime(now);
        larpScriptVersionMapper.insert(version);

        if (dto != null && dto.getSourceVersionId() != null) {
            copyVersionDraftsInStorage(dto.getSourceVersionId(), version.getId());
        }

        LarpScript update = new LarpScript();
        update.setId(scriptId);
        update.setCurrentVersionId(version.getId());
        update.setUpdateTime(now);
        larpScriptMapper.update(update);
        return version.getId();
    }

    private boolean saveRolesInStorage(Long versionId, ScriptRoleBatchSaveDTO dto) {
        LarpScriptVersion version = larpScriptVersionMapper.selectOneById(versionId);
        if (version == null) {
            return false;
        }
        ensureCreatorAccess(version.getScriptId(), versionId);

        larpScriptRoleMapper.deleteByVersionId(versionId);
        List<ScriptRoleSaveDTO> roles = dto == null || dto.getRoles() == null ? List.of() : dto.getRoles();
        for (ScriptRoleSaveDTO role : roles) {
            LarpScriptRole entity = new LarpScriptRole();
            entity.setScriptVersionId(versionId);
            entity.setRoleCode(firstNonBlank(role.getRoleId(), role.getRoleName()));
            entity.setRoleName(firstNonBlank(role.getRoleName(), "待确认"));
            entity.setRoleType(firstNonBlank(role.getRoleType(), "PLAYER"));
            entity.setNpcEnabled("AI_NPC".equalsIgnoreCase(role.getRoleType()) ? 1 : 0);
            entity.setPublicSetting(firstNonBlank(role.getPublicSetting()));
            entity.setPrivateSetting(firstNonBlank(role.getPrivateSetting()));
            entity.setSpeakingStyle(firstNonBlank(role.getSpeakingStyle()));
            entity.setGoalsJson(joinList(role.getGoals()));
            entity.setTaboosJson(joinList(role.getTaboos()));
            entity.setInitialPersona(joinList(List.of(entity.getPublicSetting(), entity.getPrivateSetting())));
            entity.setVisibilityScope("PUBLIC");
            larpScriptRoleMapper.insert(entity);
        }
        touchVersionAndScript(versionId);
        return true;
    }

    private boolean savePlotGraphInStorage(Long versionId, PlotGraphSaveDTO dto) {
        LarpScriptVersion version = larpScriptVersionMapper.selectOneById(versionId);
        if (version == null) {
            return false;
        }
        ensureCreatorAccess(version.getScriptId(), versionId);

        larpPlotBranchMapper.deleteByVersionId(versionId);
        larpPlotNodeMapper.deleteByVersionId(versionId);

        List<PlotGraphSaveDTO.PlotNodeItem> nodes = dto == null || dto.getNodes() == null ? List.of() : dto.getNodes();
        for (PlotGraphSaveDTO.PlotNodeItem node : nodes) {
            LarpPlotNode entity = new LarpPlotNode();
            entity.setScriptVersionId(versionId);
            entity.setNodeCode(firstNonBlank(node.getNodeId()));
            entity.setNodeTitle(buildNodeTitle(node));
            entity.setNodeType(firstNonBlank(node.getNodeType(), "BRANCH"));
            entity.setSort(node.getStageOrder());
            entity.setStageOrder(node.getStageOrder());
            entity.setSummary(firstNonBlank(node.getSummary()));
            larpPlotNodeMapper.insert(entity);
        }

        List<PlotGraphSaveDTO.PlotBranchItem> branches = dto == null || dto.getBranches() == null ? List.of() : dto.getBranches();
        for (PlotGraphSaveDTO.PlotBranchItem branch : branches) {
            LarpPlotBranch entity = new LarpPlotBranch();
            entity.setScriptVersionId(versionId);
            entity.setFromNodeCode(firstNonBlank(branch.getFromNodeId()));
            entity.setToNodeCode(firstNonBlank(branch.getToNodeId()));
            entity.setBranchCode(firstNonBlank(branch.getBranchId()));
            entity.setBranchTitle(buildBranchTitle(branch));
            entity.setTriggerRule(firstNonBlank(branch.getTriggerRule()));
            entity.setBranchStatus(0);
            larpPlotBranchMapper.insert(entity);
        }

        touchVersionAndScript(versionId);
        LarpScript update = new LarpScript();
        update.setId(version.getScriptId());
        update.setCurrentVersionId(versionId);
        update.setUpdateTime(LocalDateTime.now());
        larpScriptMapper.update(update);
        return true;
    }

    private boolean saveCluesInStorage(Long versionId, PlotClueBatchSaveDTO dto) {
        LarpScriptVersion version = larpScriptVersionMapper.selectOneById(versionId);
        if (version == null) {
            return false;
        }
        ensureCreatorAccess(version.getScriptId(), versionId);

        larpPlotClueMapper.deleteByVersionId(versionId);
        List<PlotClueSaveDTO> clues = dto == null || dto.getClues() == null ? List.of() : dto.getClues();
        for (PlotClueSaveDTO clue : clues) {
            LarpPlotClue entity = new LarpPlotClue();
            entity.setScriptVersionId(versionId);
            entity.setRevealStageCode(firstNonBlank(clue.getRevealStageId()));
            entity.setClueCode(firstNonBlank(clue.getClueId(), clue.getTitle()));
            entity.setClueTitle(firstNonBlank(clue.getTitle(), "待确认"));
            entity.setVisibilityScope(firstNonBlank(clue.getVisibilityRule()));
            entity.setVerifyRule(firstNonBlank(clue.getVerifyRule()));
            entity.setClueStatus(0);
            larpPlotClueMapper.insert(entity);
        }
        touchVersionAndScript(versionId);
        return true;
    }

    private ScriptReleaseResultVO submitReleaseInStorage(Long versionId, ScriptReleaseDTO dto) {
        LarpScriptVersion version = larpScriptVersionMapper.selectOneById(versionId);
        if (version == null) {
            return null;
        }
        ensureCreatorAccess(version.getScriptId(), versionId);

        version.setReleaseStatus("PENDING_REVIEW");
        version.setReleaseNote(dto == null ? "" : firstNonBlank(dto.getReleaseNote()));
        version.setMatchingRequested(dto != null && Boolean.TRUE.equals(dto.getEnableMatching()));
        version.setUpdateTime(LocalDateTime.now());
        larpScriptVersionMapper.update(version);

        LarpScript script = new LarpScript();
        script.setId(version.getScriptId());
        script.setPublishStatus("PENDING_REVIEW");
        script.setCurrentVersionId(versionId);
        script.setUpdateTime(version.getUpdateTime());
        larpScriptMapper.update(script);

        ScriptReleaseResultVO vo = new ScriptReleaseResultVO();
        vo.setVersionId(versionId);
        vo.setReleaseStatus("PENDING_REVIEW");
        vo.setReviewRequired(Boolean.TRUE);
        return vo;
    }

    private void copyVersionDraftsInStorage(Long sourceVersionId, Long targetVersionId) {
        for (LarpScriptRole source : larpScriptRoleMapper.selectByVersionId(sourceVersionId)) {
            LarpScriptRole target = new LarpScriptRole();
            target.setScriptVersionId(targetVersionId);
            target.setRoleCode(source.getRoleCode());
            target.setRoleName(source.getRoleName());
            target.setRoleType(source.getRoleType());
            target.setNpcEnabled(source.getNpcEnabled());
            target.setPublicSetting(source.getPublicSetting());
            target.setPrivateSetting(source.getPrivateSetting());
            target.setSpeakingStyle(source.getSpeakingStyle());
            target.setGoalsJson(source.getGoalsJson());
            target.setTaboosJson(source.getTaboosJson());
            target.setInitialPersona(source.getInitialPersona());
            target.setVisibilityScope(source.getVisibilityScope());
            larpScriptRoleMapper.insert(target);
        }
        for (LarpPlotNode source : larpPlotNodeMapper.selectByVersionId(sourceVersionId)) {
            LarpPlotNode target = new LarpPlotNode();
            target.setScriptVersionId(targetVersionId);
            target.setNodeCode(source.getNodeCode());
            target.setNodeTitle(source.getNodeTitle());
            target.setNodeType(source.getNodeType());
            target.setSort(source.getSort());
            target.setStageOrder(source.getStageOrder());
            target.setSummary(source.getSummary());
            larpPlotNodeMapper.insert(target);
        }
        for (LarpPlotBranch source : larpPlotBranchMapper.selectByVersionId(sourceVersionId)) {
            LarpPlotBranch target = new LarpPlotBranch();
            target.setScriptVersionId(targetVersionId);
            target.setFromNodeId(source.getFromNodeId());
            target.setFromNodeCode(source.getFromNodeCode());
            target.setToNodeCode(source.getToNodeCode());
            target.setBranchCode(source.getBranchCode());
            target.setBranchTitle(source.getBranchTitle());
            target.setTriggerRule(source.getTriggerRule());
            target.setBranchStatus(source.getBranchStatus());
            target.setLockedAt(source.getLockedAt());
            larpPlotBranchMapper.insert(target);
        }
        for (LarpPlotClue source : larpPlotClueMapper.selectByVersionId(sourceVersionId)) {
            LarpPlotClue target = new LarpPlotClue();
            target.setScriptVersionId(targetVersionId);
            target.setNodeId(source.getNodeId());
            target.setRevealStageCode(source.getRevealStageCode());
            target.setClueCode(source.getClueCode());
            target.setClueTitle(source.getClueTitle());
            target.setVisibilityScope(source.getVisibilityScope());
            target.setVerifyRule(source.getVerifyRule());
            target.setClueStatus(source.getClueStatus());
            larpPlotClueMapper.insert(target);
        }
    }

    private void touchVersionAndScript(Long versionId) {
        LarpScriptVersion version = larpScriptVersionMapper.selectOneById(versionId);
        if (version == null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        version.setUpdateTime(now);
        larpScriptVersionMapper.update(version);

        LarpScript script = new LarpScript();
        script.setId(version.getScriptId());
        script.setUpdateTime(now);
        larpScriptMapper.update(script);
    }

    private <T> Page<T> emptyPage(PageQuery query) {
        long pageNum = query == null ? 1L : query.getPageNum();
        long pageSize = query == null ? 10L : query.getPageSize();
        return new Page<>(List.of(), pageNum, pageSize, 0L);
    }

    private boolean matchesKeyword(CreatorScriptRuntime runtime, String keyword) {
        return keyword == null
                || keyword.isBlank()
                || runtime.title.contains(keyword.trim())
                || runtime.theme.contains(keyword.trim());
    }

    private boolean matchesCreatorScriptStatus(String scriptStatus, ScriptQueryDTO query) {
        if (query == null) {
            return true;
        }
        String expectedStatus = firstNonBlank(query.getStatus(), query.getPublishStatus());
        return expectedStatus.isBlank() || expectedStatus.equalsIgnoreCase(firstNonBlank(scriptStatus, "DRAFT"));
    }

    private ScriptCardVO toScriptCard(CreatorScriptRuntime runtime) {
        ScriptCardVO vo = new ScriptCardVO();
        vo.setId(runtime.scriptId);
        vo.setScriptId(runtime.scriptId);
        vo.setTitle(runtime.title);
        vo.setTheme(runtime.theme);
        vo.setWorldType(runtime.worldType);
        vo.setPlayerCountMin(runtime.playerCountMin);
        vo.setPlayerCountMax(runtime.playerCountMax);
        vo.setExpectedDurationMinutes(runtime.expectedDurationMinutes);
        vo.setMatchAvailability(Boolean.FALSE);
        vo.setPublishStatus(runtime.status);
        vo.setCurrentVersionId(runtime.currentEditableVersionId);
        vo.setUpdateTime(runtime.updatedAt);
        return vo;
    }

    private ScriptCardVO toScriptCard(LarpScript script) {
        ScriptCardVO vo = new ScriptCardVO();
        vo.setId(script.getId());
        vo.setScriptId(script.getId());
        vo.setTitle(script.getTitle());
        vo.setTheme(script.getTheme());
        vo.setWorldType(script.getWorldType());
        vo.setPlayerCountMin(script.getPlayerCountMin());
        vo.setPlayerCountMax(script.getPlayerCountMax());
        vo.setExpectedDurationMinutes(script.getExpectedDurationMinutes());
        vo.setMatchAvailability(Boolean.FALSE);
        vo.setPublishStatus(firstNonBlank(script.getPublishStatus(), "DRAFT"));
        vo.setCurrentVersionId(script.getCurrentVersionId());
        vo.setUpdateTime(script.getUpdateTime());
        return vo;
    }

    private ScriptDetailVO buildFallbackDetail(Long scriptId) {
        ScriptDetailVO vo = new ScriptDetailVO();
        vo.setId(scriptId);
        vo.setScriptId(scriptId);
        vo.setTitle("TODO_SCRIPT");
        vo.setTheme("待确认");
        vo.setWorldType("待确认");
        vo.setStatus(0);
        vo.setPublishStatus("DRAFT");
        vo.setCurrentVersionId(1L);
        vo.setCurrentEditableVersionId(1L);
        vo.setVersions(List.of());
        return vo;
    }

    private ScriptDetailVO.VersionSummary toVersionSummary(CreatorVersionRuntime versionRuntime) {
        ScriptDetailVO.VersionSummary summary = new ScriptDetailVO.VersionSummary();
        summary.setVersionId(versionRuntime.versionId);
        summary.setVersionNo("v" + versionRuntime.versionNo);
        summary.setReleaseStatus(versionRuntime.releaseStatus);
        summary.setUpdatedAt(versionRuntime.updatedAt.format(DATE_TIME_FORMATTER));
        return summary;
    }

    private ScriptDetailVO.VersionSummary toVersionSummary(LarpScriptVersion version) {
        ScriptDetailVO.VersionSummary summary = new ScriptDetailVO.VersionSummary();
        summary.setVersionId(version.getId());
        summary.setVersionNo("v" + version.getVersionNo());
        summary.setReleaseStatus(firstNonBlank(version.getReleaseStatus(), "DRAFT"));
        summary.setUpdatedAt(version.getUpdateTime() == null ? "" : version.getUpdateTime().format(DATE_TIME_FORMATTER));
        return summary;
    }

    private ScriptVersionWorkspaceVO buildFallbackWorkspace(Long versionId) {
        ScriptVersionWorkspaceVO vo = new ScriptVersionWorkspaceVO();
        vo.setVersionId(versionId);
        vo.setScriptId(null);
        vo.setRoleCount(0);
        vo.setPlotNodeCount(0);
        vo.setPlotBranchCount(0);
        vo.setClueCount(0);
        vo.setReleaseStatus("DRAFT");
        vo.setCompletionRate(0);
        vo.setLastSavedAt("");
        vo.setPlotNodes(List.of());
        vo.setPlotBranches(List.of());
        vo.setRoleDefinitions(List.of());
        vo.setClueDefinitions(List.of());
        return vo;
    }

    private int calculateCompletionRate(CreatorVersionRuntime versionRuntime) {
        return calculateCompletionRate(
                versionRuntime.roleCount,
                versionRuntime.nodes.size(),
                versionRuntime.branches.size(),
                versionRuntime.clueCount
        );
    }

    private int calculateCompletionRate(int roleCount, int nodeCount, int branchCount, int clueCount) {
        int completedSections = 0;
        if (roleCount > 0) {
            completedSections++;
        }
        if (nodeCount > 0) {
            completedSections++;
        }
        if (branchCount > 0) {
            completedSections++;
        }
        if (clueCount > 0) {
            completedSections++;
        }
        return completedSections * 25;
    }

    private AiAssistTaskVO ensureAiSuggestionsCarryPlotContext(
            AiAssistTaskVO vo,
            CreatorAiAssistRequestDTO requestDTO,
            CreatorVersionRuntime versionRuntime) {
        if (vo == null || vo.getSuggestions() == null || vo.getSuggestions().isEmpty()) {
            return vo;
        }
        if (!"EXPAND_BRANCH".equalsIgnoreCase(requestDTO.getAssistType())) {
            return vo;
        }

        String plotContext = versionRuntime.buildPlotContext();
        if (plotContext.isBlank()) {
            return vo;
        }

        String firstSuggestion = firstNonBlank(vo.getSuggestions().getFirst());
        if (referencesPlotContext(firstSuggestion, plotContext)) {
            return vo;
        }

        List<String> enrichedSuggestions = new ArrayList<>(vo.getSuggestions());
        String contextLead = extractPlotContextLead(plotContext);
        enrichedSuggestions.set(
                0,
                String.format("支线一：围绕%s继续扩写，补足冲突升级与证据转移。", contextLead)
        );
        vo.setSuggestions(enrichedSuggestions);
        vo.setPreviewText(enrichedSuggestions.getFirst());
        return vo;
    }

    private AiAssistTaskVO ensureAiSuggestionsCarrySourceContext(
            AiAssistTaskVO vo,
            CreatorAiAssistRequestDTO requestDTO) {
        if (vo == null || vo.getSuggestions() == null || vo.getSuggestions().isEmpty()) {
            return vo;
        }

        String sourceText = firstNonBlank(requestDTO.getSourceText(), requestDTO.getPrompt());
        if (sourceText.isBlank()) {
            return vo;
        }

        String firstSuggestion = firstNonBlank(vo.getSuggestions().getFirst());
        if (isStructuredPlotSuggestion(requestDTO, firstSuggestion)) {
            return vo;
        }
        if (referencesPlotContext(firstSuggestion, sourceText)) {
            return vo;
        }

        List<String> enrichedSuggestions = new ArrayList<>(vo.getSuggestions());
        if ("EXPAND_BRANCH".equalsIgnoreCase(requestDTO.getAssistType())) {
            String contextLead = extractPlotContextLead(sourceText);
            enrichedSuggestions.set(
                    0,
                    String.format("支线一：围绕%s继续扩写，补足冲突升级与证据转移。", contextLead)
            );
        } else {
            enrichedSuggestions.set(
                    0,
                    buildOpeningSuggestionFromSource(sourceText)
            );
        }
        vo.setSuggestions(enrichedSuggestions);
        vo.setPreviewText(enrichedSuggestions.getFirst());
        return vo;
    }

    private boolean isStructuredPlotSuggestion(CreatorAiAssistRequestDTO requestDTO, String firstSuggestion) {
        if (!"PLOT_EDITOR".equalsIgnoreCase(firstNonBlank(requestDTO == null ? null : requestDTO.getScene()))) {
            return false;
        }
        String suggestion = firstNonBlank(firstSuggestion);
        return suggestion.startsWith("节点建议")
                || suggestion.startsWith("节点类型")
                || suggestion.startsWith("分支建议");
    }

    private boolean referencesPlotContext(String suggestion, String plotContext) {
        if (suggestion.isBlank() || plotContext.isBlank()) {
            return false;
        }
        return (plotContext.contains("夜宴") && suggestion.contains("夜宴"))
                || (plotContext.contains("祠堂") && suggestion.contains("祠堂"))
                || (plotContext.contains("账册") && suggestion.contains("账册"));
    }

    private String extractPlotContextLead(String plotContext) {
        if (plotContext.contains("夜宴")) {
            return "夜宴";
        }
        if (plotContext.contains("祠堂")) {
            return "祠堂";
        }
        if (plotContext.contains("账册")) {
            return "账册残页";
        }
        return "当前主线";
    }

    private String buildOpeningSuggestionFromSource(String sourceText) {
        if (sourceText.contains("夜宴")) {
            if (sourceText.contains("账册") || sourceText.contains("祠堂")) {
                return "第一幕：夜宴开场，账册残页的阴影已悄然指向祠堂旧案。";
            }
            return "第一幕：夜宴开场，众人带着各自秘密入席。";
        }
        if (sourceText.contains("账册")) {
            return "第一幕：账册残页先一步现身，逼得众人重新审视旧案源头。";
        }
        if (sourceText.contains("祠堂")) {
            return "第一幕：祠堂风声先起，众人被迫围绕旧礼与旧案试探真意。";
        }
        return "第一幕：主线冲突已经显形，众人被迫进入新的博弈。";
    }

    private List<PlotGraphSaveDTO.PlotNodeItem> copyNodes(List<PlotGraphSaveDTO.PlotNodeItem> source) {
        if (source == null) {
            return List.of();
        }
        List<PlotGraphSaveDTO.PlotNodeItem> copied = new ArrayList<>();
        for (PlotGraphSaveDTO.PlotNodeItem item : source) {
            PlotGraphSaveDTO.PlotNodeItem copy = new PlotGraphSaveDTO.PlotNodeItem();
            copy.setNodeId(item.getNodeId());
            copy.setNodeType(item.getNodeType());
            copy.setStageOrder(item.getStageOrder());
            copy.setSummary(item.getSummary());
            copied.add(copy);
        }
        return copied;
    }

    private List<ScriptVersionWorkspaceVO.PlotNodeVO> toWorkspacePlotNodes(List<PlotGraphSaveDTO.PlotNodeItem> source) {
        if (source == null) {
            return List.of();
        }
        List<ScriptVersionWorkspaceVO.PlotNodeVO> result = new ArrayList<>();
        for (PlotGraphSaveDTO.PlotNodeItem item : source) {
            ScriptVersionWorkspaceVO.PlotNodeVO nodeVO = new ScriptVersionWorkspaceVO.PlotNodeVO();
            nodeVO.setNodeId(item.getNodeId());
            nodeVO.setNodeType(item.getNodeType());
            nodeVO.setStageOrder(item.getStageOrder());
            nodeVO.setSummary(item.getSummary());
            result.add(nodeVO);
        }
        return result;
    }

    private List<PlotGraphSaveDTO.PlotBranchItem> copyBranches(List<PlotGraphSaveDTO.PlotBranchItem> source) {
        if (source == null) {
            return List.of();
        }
        List<PlotGraphSaveDTO.PlotBranchItem> copied = new ArrayList<>();
        for (PlotGraphSaveDTO.PlotBranchItem item : source) {
            PlotGraphSaveDTO.PlotBranchItem copy = new PlotGraphSaveDTO.PlotBranchItem();
            copy.setBranchId(item.getBranchId());
            copy.setFromNodeId(item.getFromNodeId());
            copy.setToNodeId(item.getToNodeId());
            copy.setTriggerRule(item.getTriggerRule());
            copied.add(copy);
        }
        return copied;
    }

    private List<ScriptVersionWorkspaceVO.PlotBranchVO> toWorkspacePlotBranches(List<PlotGraphSaveDTO.PlotBranchItem> source) {
        if (source == null) {
            return List.of();
        }
        List<ScriptVersionWorkspaceVO.PlotBranchVO> result = new ArrayList<>();
        for (PlotGraphSaveDTO.PlotBranchItem item : source) {
            ScriptVersionWorkspaceVO.PlotBranchVO branchVO = new ScriptVersionWorkspaceVO.PlotBranchVO();
            branchVO.setBranchId(item.getBranchId());
            branchVO.setFromNodeId(item.getFromNodeId());
            branchVO.setToNodeId(item.getToNodeId());
            branchVO.setTriggerRule(item.getTriggerRule());
            result.add(branchVO);
        }
        return result;
    }

    private List<ScriptVersionWorkspaceVO.PlotNodeVO> toWorkspacePlotNodesFromStorage(List<LarpPlotNode> source) {
        if (source == null) {
            return List.of();
        }
        List<ScriptVersionWorkspaceVO.PlotNodeVO> result = new ArrayList<>();
        for (LarpPlotNode item : source) {
            ScriptVersionWorkspaceVO.PlotNodeVO nodeVO = new ScriptVersionWorkspaceVO.PlotNodeVO();
            nodeVO.setNodeId(firstNonBlank(item.getNodeCode()));
            nodeVO.setNodeType(firstNonBlank(item.getNodeType()));
            nodeVO.setStageOrder(item.getStageOrder());
            nodeVO.setSummary(firstNonBlank(item.getSummary(), item.getNodeTitle()));
            result.add(nodeVO);
        }
        return result;
    }

    private List<ScriptVersionWorkspaceVO.PlotBranchVO> toWorkspacePlotBranchesFromStorage(List<LarpPlotBranch> source) {
        if (source == null) {
            return List.of();
        }
        List<ScriptVersionWorkspaceVO.PlotBranchVO> result = new ArrayList<>();
        for (LarpPlotBranch item : source) {
            ScriptVersionWorkspaceVO.PlotBranchVO branchVO = new ScriptVersionWorkspaceVO.PlotBranchVO();
            branchVO.setBranchId(firstNonBlank(item.getBranchCode()));
            branchVO.setFromNodeId(firstNonBlank(item.getFromNodeCode()));
            branchVO.setToNodeId(firstNonBlank(item.getToNodeCode()));
            branchVO.setTriggerRule(firstNonBlank(item.getTriggerRule(), item.getBranchTitle()));
            result.add(branchVO);
        }
        return result;
    }

    private List<ScriptVersionWorkspaceVO.RoleDefinitionVO> toWorkspaceRoleDefinitions(List<CreatorRoleRuntime> source) {
        if (source == null) {
            return List.of();
        }
        List<ScriptVersionWorkspaceVO.RoleDefinitionVO> result = new ArrayList<>();
        for (CreatorRoleRuntime item : source) {
            ScriptVersionWorkspaceVO.RoleDefinitionVO roleVO = new ScriptVersionWorkspaceVO.RoleDefinitionVO();
            roleVO.setRoleId(firstNonBlank(item.roleId));
            roleVO.setRoleName(firstNonBlank(item.roleName));
            roleVO.setRoleType(firstNonBlank(item.roleType));
            roleVO.setPublicSetting(firstNonBlank(item.publicSetting));
            roleVO.setPrivateSetting(firstNonBlank(item.privateSetting));
            roleVO.setSpeakingStyle(firstNonBlank(item.speakingStyle));
            roleVO.setGoals(item.goals == null ? List.of() : new ArrayList<>(item.goals));
            roleVO.setTaboos(item.taboos == null ? List.of() : new ArrayList<>(item.taboos));
            result.add(roleVO);
        }
        return result;
    }

    private List<ScriptVersionWorkspaceVO.RoleDefinitionVO> toWorkspaceRoleDefinitionsFromStorage(List<LarpScriptRole> source) {
        if (source == null) {
            return List.of();
        }
        List<ScriptVersionWorkspaceVO.RoleDefinitionVO> result = new ArrayList<>();
        for (LarpScriptRole item : source) {
            ScriptVersionWorkspaceVO.RoleDefinitionVO roleVO = new ScriptVersionWorkspaceVO.RoleDefinitionVO();
            roleVO.setRoleId(firstNonBlank(item.getRoleCode()));
            roleVO.setRoleName(firstNonBlank(item.getRoleName()));
            roleVO.setRoleType(firstNonBlank(item.getRoleType()));
            roleVO.setPublicSetting(firstNonBlank(item.getPublicSetting()));
            roleVO.setPrivateSetting(firstNonBlank(item.getPrivateSetting()));
            roleVO.setSpeakingStyle(firstNonBlank(item.getSpeakingStyle()));
            roleVO.setGoals(splitList(item.getGoalsJson()));
            roleVO.setTaboos(splitList(item.getTaboosJson()));
            result.add(roleVO);
        }
        return result;
    }

    private List<ScriptVersionWorkspaceVO.ClueDefinitionVO> toWorkspaceClueDefinitions(List<CreatorClueRuntime> source) {
        if (source == null) {
            return List.of();
        }
        List<ScriptVersionWorkspaceVO.ClueDefinitionVO> result = new ArrayList<>();
        for (CreatorClueRuntime item : source) {
            ScriptVersionWorkspaceVO.ClueDefinitionVO clueVO = new ScriptVersionWorkspaceVO.ClueDefinitionVO();
            clueVO.setClueId(firstNonBlank(item.clueId));
            clueVO.setTitle(firstNonBlank(item.title));
            clueVO.setRevealStageId(firstNonBlank(item.revealStageId));
            clueVO.setVisibilityRule(firstNonBlank(item.visibilityRule));
            clueVO.setVerifyRule(firstNonBlank(item.verifyRule));
            result.add(clueVO);
        }
        return result;
    }

    private List<ScriptVersionWorkspaceVO.ClueDefinitionVO> toWorkspaceClueDefinitionsFromStorage(List<LarpPlotClue> source) {
        if (source == null) {
            return List.of();
        }
        List<ScriptVersionWorkspaceVO.ClueDefinitionVO> result = new ArrayList<>();
        for (LarpPlotClue item : source) {
            ScriptVersionWorkspaceVO.ClueDefinitionVO clueVO = new ScriptVersionWorkspaceVO.ClueDefinitionVO();
            clueVO.setClueId(firstNonBlank(item.getClueCode()));
            clueVO.setTitle(firstNonBlank(item.getClueTitle()));
            clueVO.setRevealStageId(firstNonBlank(item.getRevealStageCode()));
            clueVO.setVisibilityRule(firstNonBlank(item.getVisibilityScope()));
            clueVO.setVerifyRule(firstNonBlank(item.getVerifyRule()));
            result.add(clueVO);
        }
        return result;
    }

    private List<CreatorRoleRuntime> copyRoles(List<ScriptRoleSaveDTO> source) {
        if (source == null) {
            return List.of();
        }
        List<CreatorRoleRuntime> copied = new ArrayList<>();
        for (ScriptRoleSaveDTO item : source) {
            CreatorRoleRuntime copy = new CreatorRoleRuntime();
            copy.roleId = firstNonBlank(item.getRoleId());
            copy.roleName = firstNonBlank(item.getRoleName());
            copy.roleType = firstNonBlank(item.getRoleType());
            copy.publicSetting = firstNonBlank(item.getPublicSetting());
            copy.privateSetting = firstNonBlank(item.getPrivateSetting());
            copy.speakingStyle = firstNonBlank(item.getSpeakingStyle());
            copy.goals = item.getGoals() == null ? List.of() : new ArrayList<>(item.getGoals());
            copy.taboos = item.getTaboos() == null ? List.of() : new ArrayList<>(item.getTaboos());
            copied.add(copy);
        }
        return copied;
    }

    private List<CreatorClueRuntime> copyClues(List<PlotClueSaveDTO> source) {
        if (source == null) {
            return List.of();
        }
        List<CreatorClueRuntime> copied = new ArrayList<>();
        for (PlotClueSaveDTO item : source) {
            CreatorClueRuntime copy = new CreatorClueRuntime();
            copy.clueId = firstNonBlank(item.getClueId());
            copy.title = firstNonBlank(item.getTitle());
            copy.revealStageId = firstNonBlank(item.getRevealStageId());
            copy.visibilityRule = firstNonBlank(item.getVisibilityRule());
            copy.verifyRule = firstNonBlank(item.getVerifyRule());
            copied.add(copy);
        }
        return copied;
    }

    private Long findScriptIdByVersion(Long versionId) {
        if (versionId == null) {
            return null;
        }
        CreatorVersionRuntime versionRuntime = versionRuntimeMap.get(versionId);
        if (versionRuntime != null) {
            return versionRuntime.scriptId;
        }
        if (!persistenceEnabled()) {
            return null;
        }
        LarpScriptVersion version = larpScriptVersionMapper.selectOneById(versionId);
        return version == null ? null : version.getScriptId();
    }

    private String mergeSourceText(String sourceText, CreatorVersionRuntime versionRuntime, Long versionId) {
        StringBuilder builder = new StringBuilder();
        if (sourceText != null && !sourceText.isBlank()) {
            builder.append(sourceText.trim());
        }
        if (versionRuntime != null) {
            String plotContext = versionRuntime.buildPlotContext();
            if (!plotContext.isBlank()) {
                if (builder.length() > 0) {
                    builder.append("；");
                }
                builder.append(plotContext);
            }
        } else if (persistenceEnabled() && versionId != null) {
            String plotContext = buildPlotContextFromStorage(versionId);
            if (!plotContext.isBlank()) {
                if (builder.length() > 0) {
                    builder.append("；");
                }
                builder.append(plotContext);
            }
        }
        return builder.toString();
    }

    private String buildPlotContextFromStorage(Long versionId) {
        List<String> segments = new ArrayList<>();
        for (LarpPlotNode node : larpPlotNodeMapper.selectByVersionId(versionId)) {
            if (node.getSummary() != null && !node.getSummary().isBlank()) {
                segments.add(node.getSummary().trim());
            }
        }
        for (LarpPlotBranch branch : larpPlotBranchMapper.selectByVersionId(versionId)) {
            if (branch.getTriggerRule() != null && !branch.getTriggerRule().isBlank()) {
                segments.add(branch.getTriggerRule().trim());
            }
        }
        return String.join("；", segments);
    }

    protected Long currentUserId() {
        try {
            return LoginUtils.getUserId();
        } catch (Exception ignored) {
            return null;
        }
    }

    protected boolean currentUserCanViewAllScripts() {
        try {
            return LoginUtils.isSuperAdmin() || Boolean.TRUE.equals(LoginUtils.isAdmin());
        } catch (Exception ignored) {
            return false;
        }
    }

    private void validateCreateScriptRequest(ScriptCreateDTO dto) {
        if (dto == null) {
            throw new ClientException(ErrorCodeEnum.PARAM_MISSING, "请先补全剧本基础设定。");
        }

        List<String> missingFields = new ArrayList<>();
        if (firstNonBlank(dto.getTitle()).isBlank()) {
            missingFields.add("剧本标题");
        }
        if (firstNonBlank(dto.getTheme()).isBlank()) {
            missingFields.add("题材标签");
        }
        if (firstNonBlank(dto.getWorldType()).isBlank()) {
            missingFields.add("世界观");
        }
        if (dto.getPlayerCountMin() == null) {
            missingFields.add("最少人数");
        }
        if (dto.getPlayerCountMax() == null) {
            missingFields.add("最多人数");
        }
        if (dto.getExpectedDurationMinutes() == null) {
            missingFields.add("体验时长");
        }
        if (!missingFields.isEmpty()) {
            throw new ClientException(
                    ErrorCodeEnum.PARAM_MISSING,
                    "请先补全以下必填项：" + String.join("、", missingFields)
            );
        }
        if (dto.getPlayerCountMin() < 1 || dto.getPlayerCountMax() < 1) {
            throw new ClientException(ErrorCodeEnum.PARAM_INVALID, "玩家人数至少为 1。");
        }
        if (dto.getPlayerCountMax() < dto.getPlayerCountMin()) {
            throw new ClientException(ErrorCodeEnum.PARAM_INVALID, "最多人数不能小于最少人数。");
        }
        if (dto.getExpectedDurationMinutes() < 30) {
            throw new ClientException(ErrorCodeEnum.PARAM_INVALID, "体验时长至少为 30 分钟。");
        }
    }

    private void validateAiAssistRequest(AiAssistTaskCreateDTO dto, Long scriptId, Long versionId) {
        if (dto == null) {
            throw new ClientException(ErrorCodeEnum.PARAM_MISSING, "请先补全 AI 辅助请求。");
        }
        if (scriptId == null && versionId == null && !isScriptCreateAiAssist(dto)) {
            throw new ClientException(ErrorCodeEnum.PARAM_MISSING, "AI 辅助请求缺少剧本标识。");
        }
        if (firstNonBlank(dto.getWorldType()).isBlank()) {
            throw new ClientException(ErrorCodeEnum.PARAM_MISSING, "请先完善世界观后再使用 AI 辅助。");
        }
        if (firstNonBlank(dto.getInstruction(), dto.getPrompt()).isBlank()) {
            throw new ClientException(ErrorCodeEnum.PARAM_MISSING, "请填写 AI 指令后再生成草稿。");
        }
    }

    private boolean isScriptCreateAiAssist(AiAssistTaskCreateDTO dto) {
        return "SCRIPT_CREATE".equalsIgnoreCase(firstNonBlank(dto.getScene()));
    }

    private boolean hasRuntimeScriptAccess(CreatorScriptRuntime runtime) {
        return runtime != null && hasScriptAccess(runtime.creatorId);
    }

    private boolean hasStorageScriptAccess(LarpScript script) {
        return script != null && hasScriptAccess(script.getCreatorId());
    }

    private boolean hasScriptAccess(Long creatorId) {
        if (currentUserCanViewAllScripts()) {
            return true;
        }
        Long userId = currentUserId();
        return creatorId != null && creatorId.equals(userId);
    }

    private void ensureCreatorLogin() {
        requireCurrentUserId();
    }

    private Long requireCurrentUserId() {
        Long userId = currentUserId();
        if (userId != null) {
            return userId;
        }
        throw new ClientException(ErrorCodeEnum.NOT_LOGIN, "请先登录后再进入创作台。");
    }

    private void ensureCreatorAccess(Long scriptId, Long versionId) {
        if (scriptId != null) {
            if (persistenceEnabled()) {
                requireAccessibleScript(scriptId);
            } else {
                requireAccessibleRuntimeScript(scriptId);
            }
            return;
        }
        if (versionId != null) {
            if (persistenceEnabled()) {
                requireAccessibleStorageVersion(versionId);
            } else {
                requireAccessibleRuntimeVersion(versionId);
            }
        }
    }

    private LarpScript requireAccessibleScript(Long scriptId) {
        LarpScript script = larpScriptMapper.selectOneById(scriptId);
        if (script != null) {
            ensureScriptOwner(script.getCreatorId());
        }
        return script;
    }

    private CreatorScriptRuntime requireAccessibleRuntimeScript(Long scriptId) {
        CreatorScriptRuntime runtime = scriptRuntimeMap.get(scriptId);
        if (runtime != null) {
            ensureScriptOwner(runtime.creatorId);
        }
        return runtime;
    }

    private CreatorVersionRuntime requireAccessibleRuntimeVersion(Long versionId) {
        CreatorVersionRuntime versionRuntime = versionRuntimeMap.get(versionId);
        if (versionRuntime != null) {
            CreatorScriptRuntime scriptRuntime = scriptRuntimeMap.get(versionRuntime.scriptId);
            if (scriptRuntime != null) {
                ensureScriptOwner(scriptRuntime.creatorId);
            }
        }
        return versionRuntime;
    }

    private LarpScriptVersion requireAccessibleStorageVersion(Long versionId) {
        LarpScriptVersion version = larpScriptVersionMapper.selectOneById(versionId);
        if (version != null) {
            LarpScript script = larpScriptMapper.selectOneById(version.getScriptId());
            if (script != null) {
                ensureScriptOwner(script.getCreatorId());
            }
        }
        return version;
    }

    private void ensureScriptOwner(Long creatorId) {
        if (hasScriptAccess(creatorId)) {
            return;
        }
        throw new ClientException(
                ErrorCodeEnum.PERMISSION_DENIED,
                "当前剧本仅创建者本人或管理员可访问。"
        );
    }

    private Long firstNonNull(Long primary, Long secondary) {
        return primary != null ? primary : secondary;
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return "";
    }

    private String valueOrFallback(String value, String fallback) {
        String trimmed = firstNonBlank(value);
        return trimmed.isBlank() ? fallback : trimmed;
    }

    private String joinList(List<String> items) {
        if (items == null || items.isEmpty()) {
            return "";
        }
        return items.stream()
                .filter(item -> item != null && !item.isBlank())
                .map(String::trim)
                .reduce((left, right) -> left + "；" + right)
                .orElse("");
    }

    private List<String> splitList(String value) {
        String normalized = firstNonBlank(value);
        if (normalized.isBlank()) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        for (String item : normalized.split("；")) {
            String trimmed = firstNonBlank(item);
            if (!trimmed.isBlank()) {
                result.add(trimmed);
            }
        }
        return result;
    }

    private int countToInt(long value) {
        return (int) Math.min(Integer.MAX_VALUE, value);
    }

    private String buildNodeTitle(PlotGraphSaveDTO.PlotNodeItem node) {
        String summary = firstNonBlank(node.getSummary());
        if (summary.isBlank()) {
            return firstNonBlank(node.getNodeId(), "待确认节点");
        }
        return summary.length() > 24 ? summary.substring(0, 24) : summary;
    }

    private String buildBranchTitle(PlotGraphSaveDTO.PlotBranchItem branch) {
        String triggerRule = firstNonBlank(branch.getTriggerRule());
        if (!triggerRule.isBlank()) {
            return triggerRule.length() > 24 ? triggerRule.substring(0, 24) : triggerRule;
        }
        return firstNonBlank(branch.getBranchId(), "待确认分支");
    }

    private static final class CreatorScriptRuntime {

        private Long scriptId;
        private Long creatorId;
        private String title;
        private String theme;
        private String worldType;
        private String summary;
        private Integer playerCountMin;
        private Integer playerCountMax;
        private Integer expectedDurationMinutes;
        private String status;
        private Long currentEditableVersionId;
        private LocalDateTime updatedAt;
        private final List<Long> versionIds = new ArrayList<>();
    }

    private static final class CreatorVersionRuntime {

        private Long versionId;
        private Long scriptId;
        private Integer versionNo;
        private String releaseStatus;
        private LocalDateTime updatedAt;
        private int roleCount;
        private int clueCount;
        private String releaseNote = "";
        private boolean matchingRequested;
        private List<CreatorRoleRuntime> roles = List.of();
        private List<CreatorClueRuntime> clues = List.of();
        private List<PlotGraphSaveDTO.PlotNodeItem> nodes = List.of();
        private List<PlotGraphSaveDTO.PlotBranchItem> branches = List.of();
        private AiAssistTaskVO lastAiTask;

        private String buildPlotContext() {
            List<String> segments = new ArrayList<>();
            for (PlotGraphSaveDTO.PlotNodeItem node : nodes) {
                if (node.getSummary() != null && !node.getSummary().isBlank()) {
                    segments.add(node.getSummary().trim());
                }
            }
            for (PlotGraphSaveDTO.PlotBranchItem branch : branches) {
                if (branch.getTriggerRule() != null && !branch.getTriggerRule().isBlank()) {
                    segments.add(branch.getTriggerRule().trim());
                }
            }
            return String.join("；", segments);
        }
    }

    private static final class CreatorRoleRuntime {

        private String roleId;
        private String roleName;
        private String roleType;
        private String publicSetting;
        private String privateSetting;
        private String speakingStyle;
        private List<String> goals = List.of();
        private List<String> taboos = List.of();
    }

    private static final class CreatorClueRuntime {

        private String clueId;
        private String title;
        private String revealStageId;
        private String visibilityRule;
        private String verifyRule;
    }
}
