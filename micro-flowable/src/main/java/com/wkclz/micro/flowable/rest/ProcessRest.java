package com.wkclz.micro.flowable.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.flowable.client.config.FlowableClient;
import com.wkclz.micro.flowable.bean.constant.FlowableConstants;
import com.wkclz.micro.flowable.bean.entity.FlowableCategory;
import com.wkclz.micro.flowable.bean.entity.FlowableNodeConfig;
import com.wkclz.micro.flowable.bean.entity.FlowableProcess;
import com.wkclz.micro.flowable.bean.entity.FlowableProcessVersion;
import com.wkclz.micro.flowable.bean.enums.ProcessVersionStatus;
import com.wkclz.micro.flowable.bean.req.*;
import com.wkclz.micro.flowable.bean.resp.*;
import com.wkclz.micro.flowable.service.FlowableCategoryService;
import com.wkclz.micro.flowable.service.FlowableNodeConfigService;
import com.wkclz.micro.flowable.service.FlowableProcessService;
import com.wkclz.micro.flowable.service.FlowableProcessVersionService;
import com.wkclz.redis.helper.RedisIdGenerator;
import com.wkclz.redis.helper.RedisLock;
import com.wkclz.tool.utils.BeanUtil;
import com.wkclz.web.bean.RemoveReq;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

@Slf4j
@Tag(name = "1.管理端-流程管理", description = "流程管理接口（主表 + 版本表，草稿=最大已占用版本号+1）")
@RestController
@RequestMapping(Route.PREFIX)
@Validated
public class ProcessRest {

    /** 流程编码格式：字母开头，仅字母/数字/下划线/中划线，1~64 位（编码同时作为 BPMN process id） */
    private static final Pattern PROCESS_CODE_PATTERN = Pattern.compile("^[a-zA-Z][a-zA-Z0-9_-]{0,63}$");

    @Resource
    private RedisIdGenerator redisIdGenerator;
    @Resource
    private RedisLock redisLock;
    @Resource
    private FlowableClient flowableClient;
    @Resource
    private FlowableCategoryService categoryService;
    @Resource
    private FlowableProcessService processService;
    @Resource
    private FlowableProcessVersionService versionService;
    @Resource
    private FlowableNodeConfigService nodeConfigService;

    @Operation(summary = "1.流程-分页查询", description = "一条流程一条记录，聚合最新版本号与状态")
    @GetMapping(Route.ADMIN_PROCESS_PAGE)
    public R<PageData<ProcessPageResp>> page(@Valid ProcessPageReq req) {
        return R.ok(processService.getProcessPage(req));
    }

    @Operation(summary = "2.流程-详情", description = "主表 + 指定版本（缺省草稿优先，无草稿取最新已发布），含节点配置")
    @GetMapping(Route.ADMIN_PROCESS_INFO)
    public R<ProcessInfoResp> info(@Valid ProcessInfoReq req) {
        FlowableProcess process = getProcessOrThrow(req.getId());
        FlowableProcessVersion version = resolveVersion(process.getProcessCode(), req.getProcessVersion());
        if (version == null) {
            throw ValidationException.of("流程无任何版本");
        }
        ProcessInfoResp resp = BeanUtil.cp(process, ProcessInfoResp.class);
        resp.setCategoryName(findCategoryName(process.getCategory()));
        resp.setProcessVersion(version.getProcessVersion());
        resp.setStatus(version.getStatus());
        resp.setXmlContent(version.getXmlContent());
        resp.setFormKey(version.getFormKey());
        resp.setVersionRowId(version.getId());
        resp.setVersionRowVersion(version.getVersion());
        List<FlowableNodeConfig> nodes = nodeConfigService.selectByProcessCodeAndVersion(
                process.getProcessCode(), version.getProcessVersion());
        resp.setNodes(BeanUtil.cp(nodes, NodeConfigResp.class));
        return R.ok(resp);
    }

    @Operation(summary = "3.流程-创建", description = "创建主表 + 初始草稿版本行（process_version=1），解析 XML 生成节点配置")
    @PostMapping(Route.ADMIN_PROCESS_CREATE)
    @Transactional(rollbackFor = Exception.class)
    public R<ProcessUploadResp> create(@Valid @RequestBody ProcessUploadReq req) {
        log.info("创建流程: processName={}, processCode={}", req.getProcessName(), req.getProcessCode());
        String processCode = resolveProcessCode(req);
        // 保存时归一化 process id/name 为流程表设置，入库与节点解析均基于归一化后 XML
        String xmlContent = processService.normalizeProcess(req.getXmlContent(), processCode, req.getProcessName());
        FlowableProcess process = new FlowableProcess();
        process.setProcessCode(processCode);
        process.setProcessName(req.getProcessName());
        process.setCategory(req.getCategory());
        processService.insert(process);

        // 初始草稿版本行（版本号=1）
        FlowableProcessVersion version = new FlowableProcessVersion();
        version.setProcessCode(processCode);
        version.setProcessVersion(1);
        version.setStatus(ProcessVersionStatus.DRAFT.name());
        version.setXmlContent(xmlContent);
        version.setFormKey(req.getFormKey());
        versionService.insert(version);

        // 解析 XML 提取节点，自动生成 node_config（首次创建无存量节点，全部新增）
        nodeConfigService.syncFromXml(processCode, version.getProcessVersion(), xmlContent);

        ProcessUploadResp resp = new ProcessUploadResp();
        resp.setProcessId(process.getId());
        resp.setProcessCode(processCode);
        resp.setProcessVersion(version.getProcessVersion());
        return R.ok(resp);
    }

    /** 解析流程编码：指定编码校验格式与唯一性后采用；空白走自动生成 */
    private String resolveProcessCode(ProcessUploadReq req) {
        String specified = req.getProcessCode();
        if (specified == null || specified.isBlank()) {
            log.info("未指定流程编码，自动生成");
            return redisIdGenerator.generateIdWithPrefix(FlowableConstants.PROCESS_CODE_PREFIX);
        }
        String code = specified.trim();
        if (!PROCESS_CODE_PATTERN.matcher(code).matches()) {
            log.warn("指定流程编码格式非法: processCode={}", code);
            throw ValidationException.of("流程编码格式非法：须字母开头，仅支持字母/数字/下划线/中划线，长度 1~64");
        }
        if (processService.selectByProcessCode(code) != null) {
            log.warn("指定流程编码已存在: processCode={}", code);
            throw ValidationException.of("流程编码已存在: " + code);
        }
        log.info("采用指定流程编码: processCode={}", code);
        return code;
    }

    @Operation(summary = "4.流程-保存", description = "名称/分类更新主表（version 乐观锁）；XML/表单保存草稿（无草稿时从最新已发布版本继承配置创建）")
    @PostMapping(Route.ADMIN_PROCESS_UPDATE)
    @Transactional(rollbackFor = Exception.class)
    public R<Integer> update(@Valid @RequestBody ProcessUpdateReq req) {
        log.info("保存流程: id={}, draftRowId={}", req.getId(), req.getDraftRowId());
        FlowableProcess process = getProcessOrThrow(req.getId());
        String processCode = process.getProcessCode();

        // 主表：名称/分类变更（version 乐观锁）
        int rows = 0;
        if (req.getProcessName() != null || req.getCategory() != null) {
            FlowableProcess mainUpdate = new FlowableProcess();
            mainUpdate.setId(process.getId());
            mainUpdate.setVersion(req.getVersion());
            if (req.getProcessName() != null) { mainUpdate.setProcessName(req.getProcessName()); }
            if (req.getCategory() != null) { mainUpdate.setCategory(req.getCategory()); }
            rows = processService.updateByIdSelective(mainUpdate);
            if (rows == 0) {
                log.warn("流程主表更新乐观锁冲突: id={}, version={}", process.getId(), req.getVersion());
                throw ValidationException.of("流程已被他人修改，请刷新后重试");
            }
        }

        // 草稿：XML/表单 key 变更
        boolean draftChanged = req.getXmlContent() != null || req.getFormKey() != null;
        if (!draftChanged) {
            return R.ok(rows);
        }
        FlowableProcessVersion draft = versionService.selectDraft(processCode);
        if (draft == null) {
            rows = createDraftFromPublished(process, req);
        } else {
            rows = updateDraft(process, draft, req);
        }
        return R.ok(rows);
    }

    /**
     * 无草稿行时创建草稿：版本号 = 最大已占用版本号 + 1；
     * 从最新已发布版本继承 XML/表单 key 与节点配置（保留人工审批配置），再应用本次修改
     */
    private int createDraftFromPublished(FlowableProcess process, ProcessUpdateReq req) {
        String processCode = process.getProcessCode();
        FlowableProcessVersion draft = new FlowableProcessVersion();
        draft.setProcessCode(processCode);
        draft.setProcessVersion(versionService.nextDraftVersion(processCode));
        draft.setStatus(ProcessVersionStatus.DRAFT.name());
        FlowableProcessVersion latestPublished = versionService.selectLatestPublished(processCode);
        if (latestPublished != null) {
            draft.setXmlContent(latestPublished.getXmlContent());
            draft.setFormKey(latestPublished.getFormKey());
            nodeConfigService.copyToVersion(processCode, latestPublished.getProcessVersion(), draft.getProcessVersion());
        }
        if (req.getXmlContent() != null) {
            draft.setXmlContent(processService.normalizeProcess(req.getXmlContent(), processCode, effectiveName(process, req.getProcessName())));
        }
        if (req.getFormKey() != null) {
            draft.setFormKey(req.getFormKey());
        }
        if (draft.getXmlContent() == null || draft.getXmlContent().isEmpty()) {
            log.warn("创建草稿失败，无可用 XML: processCode={}", processCode);
            throw ValidationException.of("BPMN XML 内容为空");
        }
        versionService.insert(draft);
        log.info("草稿版本行创建: processCode={}, processVersion={}", processCode, draft.getProcessVersion());
        nodeConfigService.syncFromXml(processCode, draft.getProcessVersion(), draft.getXmlContent());
        return 1;
    }

    /** 已有草稿行时更新：乐观锁 draftRowVersion；仅 XML 变更差量同步节点，仅名称变更回写草稿 XML process name */
    private int updateDraft(FlowableProcess process, FlowableProcessVersion draft, ProcessUpdateReq req) {
        if (req.getDraftRowVersion() == null) {
            throw ValidationException.of("draftRowVersion 不能为空");
        }
        FlowableProcessVersion update = new FlowableProcessVersion();
        update.setId(draft.getId());
        update.setVersion(req.getDraftRowVersion());
        boolean nameChanged = req.getProcessName() != null && !req.getProcessName().equals(process.getProcessName());
        boolean xmlChanged = req.getXmlContent() != null && !req.getXmlContent().equals(draft.getXmlContent());
        if (xmlChanged) {
            update.setXmlContent(processService.normalizeProcess(req.getXmlContent(), process.getProcessCode(), effectiveName(process, req.getProcessName())));
        } else if (nameChanged) {
            // 仅名称变更：改写存量草稿 XML 的 process name 后回写（幂等），节点配置不动
            update.setXmlContent(processService.normalizeProcess(draft.getXmlContent(), process.getProcessCode(), req.getProcessName()));
            log.info("仅名称变更，回写草稿 XML process name: processCode={}, processName={}", process.getProcessCode(), req.getProcessName());
        }
        if (req.getFormKey() != null) {
            update.setFormKey(req.getFormKey());
        }
        int rows = versionService.updateByIdSelective(update);
        if (rows == 0) {
            log.warn("草稿版本行更新乐观锁冲突: versionRowId={}, draftRowVersion={}", draft.getId(), req.getDraftRowVersion());
            throw ValidationException.of("流程已被他人修改，请刷新后重试");
        }
        if (xmlChanged) {
            // 仅 XML 变更时差量同步节点，与节点无关的修改不动节点配置
            nodeConfigService.syncFromXml(process.getProcessCode(), draft.getProcessVersion(), update.getXmlContent());
        }
        return rows;
    }

    private String effectiveName(FlowableProcess process, String reqName) {
        return reqName != null ? reqName : process.getProcessName();
    }

    @Operation(summary = "5.流程-删除", description = "级联删除主表 + 全部版本行 + 全部节点配置")
    @PostMapping(Route.ADMIN_PROCESS_REMOVE)
    @Transactional(rollbackFor = Exception.class)
    public R<Integer> remove(@Valid @RequestBody RemoveReq req) {
        log.info("删除流程: id={}", req.getId());
        FlowableProcess process = getProcessOrThrow(req.getId());
        nodeConfigService.deleteByProcessCode(process.getProcessCode());
        versionService.deleteByProcessCode(process.getProcessCode());
        FlowableProcess del = new FlowableProcess();
        del.setId(process.getId());
        return R.ok(processService.deleteById(del));
    }

    @Operation(summary = "6.流程-部署", description = "推送草稿到 Flowable Server；成功后草稿行状态翻转为 DEPLOYED 并回写 deployId/procDefId")
    @PostMapping(Route.ADMIN_PROCESS_DEPLOY)
    @Transactional(rollbackFor = Exception.class)
    public R<ProcessDeployResp> deploy(@Valid @RequestBody ProcessDeployReq req) {
        log.info("部署流程: id={}", req.getId());
        FlowableProcess process = getProcessOrThrow(req.getId());
        FlowableProcessVersion draft = versionService.selectDraft(process.getProcessCode());
        if (draft == null) {
            log.warn("部署失败，无草稿可部署: processCode={}", process.getProcessCode());
            throw ValidationException.of("无草稿可部署，请先保存");
        }
        // 流程级串行锁防并发重复部署（重复部署会在引擎产生多余版本），获取失败快速拒绝
        String lockKey = FlowableConstants.DEPLOY_LOCK_PREFIX + process.getProcessCode();
        String requestId = redisLock.tryLock(lockKey, FlowableConstants.DEPLOY_LOCK_SECONDS, TimeUnit.SECONDS);
        if (requestId == null) {
            log.warn("部署锁被占用，拒绝并发部署: id={}, processCode={}", req.getId(), process.getProcessCode());
            throw ValidationException.of("该流程正在部署中，请稍后重试");
        }
        try {
            return doDeploy(process, draft);
        } finally {
            redisLock.releaseLock(lockKey, requestId);
        }
    }

    /** 锁内执行部署：引擎部署 → 草稿行状态翻转 + 回写 deployId/procDefId（乐观锁） */
    private R<ProcessDeployResp> doDeploy(FlowableProcess process, FlowableProcessVersion draft) {
        com.wkclz.flowable.client.bean.req.ProcessDeployReq deployReq = new com.wkclz.flowable.client.bean.req.ProcessDeployReq();
        deployReq.setName(process.getProcessCode() + ".bpmn20.xml");
        // process id/name 已在保存时归一化；部署前将分类编码写入 targetNamespace，
        // 引擎 ProcessDefinition.category 取自该属性（DeploymentBuilder.category 仅写部署表），保证定义查询分类正确
        deployReq.setXmlContent(processService.normalizeCategory(draft.getXmlContent(), process.getCategory()));
        deployReq.setCategory(process.getCategory());
        // 按草稿版本节点配置组装审批策略，server 部署时改写部署副本 BPMN 多实例配置
        List<FlowableNodeConfig> nodes = nodeConfigService.selectByProcessCodeAndVersion(
                process.getProcessCode(), draft.getProcessVersion());
        deployReq.setNodeStrategies(nodeConfigService.buildNodeStrategies(nodes));

        R<com.wkclz.flowable.client.bean.resp.ProcessDeployResp> result = flowableClient.getDeploy().deploy(deployReq);

        com.wkclz.flowable.client.bean.resp.ProcessDeployResp deployResp = result.getData();
        String procDefId = deployResp.getProcDefId();
        // 部署必须生成流程定义，否则本地 DEPLOYED 状态将指向失效的 procDefId
        if (deployResp.getDeployId() == null || procDefId == null) {
            log.error("部署返回缺失部署/定义 ID，回滚本地回写: processCode={}, deployId={}, procDefId={}",
                    process.getProcessCode(), deployResp.getDeployId(), procDefId);
            throw ValidationException.of("部署返回数据异常，未生成流程定义");
        }
        // 草稿行状态翻转 + 部署信息回写（乐观锁）
        FlowableProcessVersion update = new FlowableProcessVersion();
        update.setId(draft.getId());
        update.setVersion(draft.getVersion());
        update.setStatus(ProcessVersionStatus.DEPLOYED.name());
        update.setDeployId(deployResp.getDeployId());
        update.setProcDefId(procDefId);
        int rows = versionService.updateByIdSelective(update);
        if (rows == 0) {
            log.warn("部署回写乐观锁冲突: versionRowId={}, version={}", draft.getId(), draft.getVersion());
            throw ValidationException.of("流程已被他人修改，请刷新后重试");
        }
        log.info("部署完成: processCode={}, processVersion={}, deployId={}",
                process.getProcessCode(), draft.getProcessVersion(), deployResp.getDeployId());

        ProcessDeployResp resp = new ProcessDeployResp();
        resp.setDeployId(deployResp.getDeployId());
        resp.setProcDefId(procDefId);
        resp.setProcessVersion(draft.getProcessVersion());
        return R.ok(resp);
    }

    @Operation(summary = "7.流程-版本删除", description = "删除指定已发布版本的引擎部署，本地对应版本行置 DISABLED（XML 快照保留）；cascade=false 默认保留已完结历史，该版本存在运行实例时引擎拒绝，true 级联删除运行实例与历史")
    @PostMapping(Route.ADMIN_PROCESS_VERSION_REMOVE)
    @Transactional(rollbackFor = Exception.class)
    public R<Void> removeVersion(@Valid @RequestBody ProcessVersionRemoveReq req) {
        log.info("删除流程版本: id={}, processVersion={}, cascade={}", req.getId(), req.getProcessVersion(), req.getCascade());
        FlowableProcess process = getProcessOrThrow(req.getId());
        FlowableProcessVersion version = versionService.selectByProcessCodeAndVersion(
                process.getProcessCode(), req.getProcessVersion());
        if (version == null) {
            log.warn("版本删除失败，版本行不存在: processCode={}, processVersion={}",
                    process.getProcessCode(), req.getProcessVersion());
            throw ValidationException.of("版本不存在");
        }
        if (!ProcessVersionStatus.DEPLOYED.name().equals(version.getStatus())) {
            log.warn("版本删除失败，状态非已发布: processCode={}, processVersion={}, status={}",
                    process.getProcessCode(), version.getProcessVersion(), version.getStatus());
            throw ValidationException.of("仅已发布版本可删除");
        }
        RemoveReq removeReq = new RemoveReq();
        try {
            removeReq.setId(Long.valueOf(version.getDeployId()));
        } catch (NumberFormatException e) {
            log.error("版本 deployId 非数字: processCode={}, processVersion={}, deployId={}",
                    process.getProcessCode(), version.getProcessVersion(), version.getDeployId());
            throw ValidationException.of("版本 deployId 非数字: " + version.getDeployId());
        }
        flowableClient.getDeploy().remove(removeReq, Boolean.TRUE.equals(req.getCascade()));
        // 本地版本行置 DISABLED（XML 快照保留，不删行；乐观锁）
        FlowableProcessVersion update = new FlowableProcessVersion();
        update.setId(version.getId());
        update.setVersion(version.getVersion());
        update.setStatus(ProcessVersionStatus.DISABLED.name());
        if (versionService.updateByIdSelective(update) == 0) {
            log.warn("版本行停用乐观锁冲突: versionRowId={}, processVersion={}", version.getId(), version.getProcessVersion());
            throw ValidationException.of("版本已被他人修改，请刷新后重试");
        }
        log.info("删除流程版本完成: processCode={}, processVersion={}", process.getProcessCode(), version.getProcessVersion());
        return R.ok();
    }

    @Operation(summary = "8.流程-版本历史", description = "按版本号降序返回全部版本（含草稿）")
    @GetMapping(Route.ADMIN_PROCESS_VERSION_LIST)
    public R<List<ProcessVersionResp>> versionList(@Valid ProcessVersionListReq req) {
        log.info("查询流程版本历史: processCode={}", req.getProcessCode());
        return R.ok(BeanUtil.cp(versionService.listByProcessCode(req.getProcessCode()), ProcessVersionResp.class));
    }

    /** 按 ID 查询流程，不存在抛业务异常 */
    private FlowableProcess getProcessOrThrow(Long id) {
        FlowableProcess process = processService.selectById(id);
        if (process == null) {
            throw ValidationException.of("流程不存在");
        }
        return process;
    }

    /** 解析详情目标版本：显式版本号优先；否则草稿优先，无草稿取最新已发布 */
    private FlowableProcessVersion resolveVersion(String processCode, Integer processVersion) {
        if (processVersion != null) {
            return versionService.selectByProcessCodeAndVersion(processCode, processVersion);
        }
        FlowableProcessVersion draft = versionService.selectDraft(processCode);
        return draft != null ? draft : versionService.selectLatestPublished(processCode);
    }

    private String findCategoryName(String categoryCode) {
        if (categoryCode == null || categoryCode.isEmpty()) {
            return null;
        }
        FlowableCategory query = new FlowableCategory();
        query.setCategoryCode(categoryCode);
        List<FlowableCategory> categories = categoryService.selectByEntity(query);
        return categories.isEmpty() ? null : categories.get(0).getCategoryName();
    }
}
