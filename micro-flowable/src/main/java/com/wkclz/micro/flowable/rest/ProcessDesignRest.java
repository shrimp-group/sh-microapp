package com.wkclz.micro.flowable.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.flowable.client.bean.req.ProcessDefPageReq;
import com.wkclz.flowable.client.bean.req.ProcessDeployReq;
import com.wkclz.flowable.client.bean.resp.ProcessDefPageResp;
import com.wkclz.flowable.client.bean.resp.ProcessDeployResp;
import com.wkclz.flowable.client.config.FlowableClient;
import com.wkclz.micro.flowable.bean.constant.FlowableConstants;
import com.wkclz.micro.flowable.bean.entity.FlowableCategory;
import com.wkclz.micro.flowable.bean.entity.FlowableNodeConfig;
import com.wkclz.micro.flowable.bean.entity.FlowableProcessDesign;
import com.wkclz.micro.flowable.bean.enums.DesignStatus;
import com.wkclz.micro.flowable.bean.req.*;
import com.wkclz.micro.flowable.bean.resp.*;
import com.wkclz.micro.flowable.service.FlowableCategoryService;
import com.wkclz.micro.flowable.service.FlowableNodeConfigService;
import com.wkclz.micro.flowable.service.FlowableProcessDesignService;
import com.wkclz.redis.helper.RedisIdGenerator;
import com.wkclz.redis.helper.RedisLock;
import com.wkclz.tool.utils.BeanUtil;
import com.wkclz.web.bean.IdReq;
import com.wkclz.web.bean.RemoveReq;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Slf4j
@Tag(name = "1.管理端-流程设计", description = "流程设计管理接口")
@RestController
@RequestMapping(Route.PREFIX)
@Validated
public class ProcessDesignRest {


    @Resource
    private RedisIdGenerator redisIdGenerator;
    @Resource
    private RedisLock redisLock;
    @Resource
    private FlowableClient flowableClient;
    @Resource
    private FlowableCategoryService categoryService;
    @Resource
    private FlowableProcessDesignService designService;
    @Resource
    private FlowableNodeConfigService nodeConfigService;

    @Operation(summary = "1.流程设计-分页查询")
    @GetMapping(Route.ADMIN_DESIGN_PAGE)
    public R<PageData<DesignPageResp>> page(@Valid DesignPageReq req) {
        return R.ok(designService.getDesignPage(req));
    }

    @Operation(summary = "2.流程设计-详情")
    @GetMapping(Route.ADMIN_DESIGN_INFO)
    public R<DesignInfoResp> info(@Valid IdReq req) {
        FlowableProcessDesign design = getDesignOrThrow(req.getId());
        DesignInfoResp resp = BeanUtil.cp(design, DesignInfoResp.class);
        // 查询节点配置
        FlowableNodeConfig nodeParam = new FlowableNodeConfig();
        nodeParam.setDesignCode(design.getDesignCode());
        List<FlowableNodeConfig> nodes = nodeConfigService.selectByEntity(nodeParam);
        resp.setNodes(BeanUtil.cp(nodes, NodeConfigResp.class));
        // 回填分类名称
        resp.setCategoryName(findCategoryName(design.getCategory()));
        return R.ok(resp);
    }

    @Operation(summary = "3.流程设计-创建")
    @PostMapping(Route.ADMIN_DESIGN_CREATE)
    @Transactional(rollbackFor = Exception.class)
    public R<DesignUploadResp> create(@Valid @RequestBody DesignUploadReq req) {
        log.info("上传流程设计: designName={}", req.getDesignName());
        String designCode = redisIdGenerator.generateIdWithPrefix(FlowableConstants.DESIGN_CODE_PREFIX);
        // 保存时归一化 process id/name 为设计表设置，入库与节点解析均基于归一化后 XML
        String xmlContent = designService.normalizeProcess(req.getXmlContent(), designCode, req.getDesignName());
        FlowableProcessDesign design = new FlowableProcessDesign();
        design.setDesignCode(designCode);
        design.setDesignName(req.getDesignName());
        design.setCategory(req.getCategory());
        design.setXmlContent(xmlContent);
        design.setFormKey(req.getFormKey());
        design.setDesignVersion(1);
        design.setStatus(DesignStatus.DRAFT.name());
        designService.insert(design);

        // 解析 XML 提取节点，自动生成 node_config（首次创建无存量节点，全部新增）
        nodeConfigService.syncFromXml(design.getDesignCode(), design.getXmlContent());

        DesignUploadResp resp = new DesignUploadResp();
        resp.setDesignId(design.getId());
        resp.setDesignCode(design.getDesignCode());
        resp.setVersion(design.getDesignVersion());
        return R.ok(resp);
    }

    @Operation(summary = "4.流程设计-修改")
    @PostMapping(Route.ADMIN_DESIGN_UPDATE)
    @Transactional(rollbackFor = Exception.class)
    public R<Integer> update(@Valid @RequestBody DesignUpdateReq req) {
        log.info("更新流程设计: id={}", req.getId());
        FlowableProcessDesign design = getDesignOrThrow(req.getId());
        FlowableProcessDesign update = new FlowableProcessDesign();
        update.setId(req.getId());
        update.setVersion(req.getVersion());
        boolean nameChanged = req.getDesignName() != null && !req.getDesignName().equals(design.getDesignName());
        if (req.getDesignName() != null) { update.setDesignName(req.getDesignName()); }
        if (req.getCategory() != null) { update.setCategory(req.getCategory()); }
        if (req.getFormKey() != null) { update.setFormKey(req.getFormKey()); }
        boolean xmlChanged = req.getXmlContent() != null && !req.getXmlContent().equals(design.getXmlContent());
        if (xmlChanged) {
            // XML 变更：以有效名称归一化 process id/name 后入库
            String effectiveName = req.getDesignName() != null ? req.getDesignName() : design.getDesignName();
            update.setXmlContent(designService.normalizeProcess(req.getXmlContent(), design.getDesignCode(), effectiveName));
        } else if (nameChanged) {
            // 仅名称变更：改写存量 XML 的 process name 后回写（幂等），节点配置不动
            update.setXmlContent(designService.normalizeProcess(design.getXmlContent(), design.getDesignCode(), req.getDesignName()));
            log.info("仅名称变更，回写存量 XML process name: id={}, designName={}", req.getId(), req.getDesignName());
        }
        // 乐观锁校验：并发修改时阻断后续节点差量同步，防止旧 XML 覆盖新节点配置
        int rows = designService.updateByIdSelective(update);
        if (rows == 0) {
            log.warn("设计更新乐观锁冲突: id={}, version={}", req.getId(), req.getVersion());
            throw ValidationException.of("设计已被他人修改，请刷新后重试");
        }
        if (xmlChanged) {
            // 仅 XML 变更时差量同步节点，与节点无关的修改不动节点配置
            nodeConfigService.syncFromXml(design.getDesignCode(), update.getXmlContent());
        }
        return R.ok(rows);
    }

    @Operation(summary = "5.流程设计-删除")
    @PostMapping(Route.ADMIN_DESIGN_REMOVE)
    @Transactional(rollbackFor = Exception.class)
    public R<Integer> remove(@Valid @RequestBody RemoveReq req) {
        log.info("删除流程设计: id={}", req.getId());
        FlowableProcessDesign design = getDesignOrThrow(req.getId());
        nodeConfigService.deleteByDesignCode(design.getDesignCode());
        FlowableProcessDesign del = new FlowableProcessDesign();
        del.setId(req.getId());
        return R.ok(designService.deleteById(del));
    }

    @Operation(summary = "6.流程设计-部署", description = "推送部署流程设计到 Flowable Server")
    @PostMapping(Route.ADMIN_DESIGN_DEPLOY)
    @Transactional(rollbackFor = Exception.class)
    public R<DesignDeployResp> deploy(@Valid @RequestBody DesignDeployReq req) {
        log.info("部署流程设计: id={}", req.getId());
        FlowableProcessDesign design = getDesignOrThrow(req.getId());
        // 设计级串行锁防并发重复部署（重复部署会在引擎产生多余版本），获取失败快速拒绝
        String lockKey = FlowableConstants.DEPLOY_LOCK_PREFIX + design.getDesignCode();
        String requestId = redisLock.tryLock(lockKey, FlowableConstants.DEPLOY_LOCK_SECONDS, TimeUnit.SECONDS);
        if (requestId == null) {
            log.warn("部署锁被占用，拒绝并发部署: id={}, designCode={}", req.getId(), design.getDesignCode());
            throw ValidationException.of("该设计正在部署中，请稍后重试");
        }
        try {
            return doDeploy(design);
        } finally {
            redisLock.releaseLock(lockKey, requestId);
        }
    }

    /** 锁内执行部署：引擎部署 → 回写 deployId/procDefId/status/design_version */
    private R<DesignDeployResp> doDeploy(FlowableProcessDesign design) {
        ProcessDeployReq deployReq = new ProcessDeployReq();
        deployReq.setName(design.getDesignCode() + ".bpmn20.xml");
        // process id/name 已在保存时归一化；部署前将分类编码写入 targetNamespace，
        // 引擎 ProcessDefinition.category 取自该属性（DeploymentBuilder.category 仅写部署表），保证定义查询分类正确
        deployReq.setXmlContent(designService.normalizeCategory(design.getXmlContent(), design.getCategory()));
        deployReq.setCategory(design.getCategory());

        R<ProcessDeployResp> result = flowableClient.getDeploy().deploy(deployReq);

        ProcessDeployResp deployResp = result.getData();
        String procDefId = deployResp.getProcDefId();
        // 部署必须生成流程定义，否则本地 DEPLOYED 状态将指向失效的 procDefId
        if (deployResp.getDeployId() == null || procDefId == null) {
            log.error("部署返回缺失部署/定义 ID，回滚本地回写: designCode={}, deployId={}, procDefId={}",
                    design.getDesignCode(), deployResp.getDeployId(), procDefId);
            throw ValidationException.of("部署返回数据异常，未生成流程定义");
        }
        // 回写部署信息；design_version 每次成功部署 +1（设计级部署计数，与引擎定义版本独立演进）
        FlowableProcessDesign update = new FlowableProcessDesign();
        update.setId(design.getId());
        update.setDeployId(deployResp.getDeployId());
        update.setProcDefId(procDefId);
        update.setStatus(DesignStatus.DEPLOYED.name());
        update.setDesignVersion(design.getDesignVersion() == null ? 2 : design.getDesignVersion() + 1);
        update.setVersion(design.getVersion());
        int rows = designService.updateByIdSelective(update);
        if (rows == 0) {
            log.warn("部署回写乐观锁冲突: id={}, version={}", design.getId(), design.getVersion());
            throw ValidationException.of("设计已被他人修改，请刷新后重试");
        }

        DesignDeployResp resp = new DesignDeployResp();
        resp.setDeployId(deployResp.getDeployId());
        resp.setProcDefId(procDefId);
        return R.ok(resp);
    }

    @Operation(summary = "7.流程设计-清理旧版本", description = "保留最新版本，删除其余旧版本部署；cascade=false 保留历史（有运行实例引擎拒绝），true 级联删除运行实例与历史")
    @PostMapping(Route.ADMIN_DESIGN_REMOVE_OLD_VERSIONS)
    public R<Integer> removeOldVersions(@Valid @RequestBody DesignCleanupReq req) {
        log.info("清理流程设计旧版本: id={}, cascade={}", req.getId(), req.getCascade());
        FlowableProcessDesign design = getDesignOrThrow(req.getId());
        ProcessDefPageReq defReq = new ProcessDefPageReq();
        defReq.setKey(design.getDesignCode());
        defReq.setSize(FlowableConstants.DEF_PAGE_QUERY_SIZE);
        // 按 total 循环分页拉取全量定义，单设计定义数超单页上限时清理不漏
        List<ProcessDefPageResp> defs = new ArrayList<>();
        while (true) {
            defReq.setCurrent((long) (defs.size() / FlowableConstants.DEF_PAGE_QUERY_SIZE) + 1);
            PageData<ProcessDefPageResp> page = flowableClient.getDefinition().page(defReq).getData();
            List<ProcessDefPageResp> records = page.getRecords();
            if (records == null || records.isEmpty()) {
                break;
            }
            defs.addAll(records);
            if (page.getTotal() == null || defs.size() >= page.getTotal()) {
                break;
            }
        }
        if (defs.isEmpty()) {
            log.info("无已部署版本，跳过清理: designCode={}", design.getDesignCode());
            return R.ok(0);
        }
        int maxVersion = defs.stream().mapToInt(ProcessDefPageResp::getVersion).max().orElse(0);
        List<ProcessDefPageResp> oldDefs = new ArrayList<>();
        for (ProcessDefPageResp def : defs) {
            if (def.getVersion() < maxVersion) {
                oldDefs.add(def);
            }
        }
        oldDefs.sort(Comparator.comparing(ProcessDefPageResp::getVersion));
        if (oldDefs.isEmpty()) {
            log.info("无旧版本，跳过清理: designCode={}, maxVersion={}", design.getDesignCode(), maxVersion);
            return R.ok(0);
        }
        boolean cascade = Boolean.TRUE.equals(req.getCascade());
        int removed = 0;
        for (ProcessDefPageResp oldDef : oldDefs) {
            RemoveReq removeReq = new RemoveReq();
            try {
                removeReq.setId(Long.valueOf(oldDef.getDeployId()));
            } catch (NumberFormatException e) {
                log.warn("旧版本 deployId 非数字: designCode={}, version={}, deployId={}", design.getDesignCode(), oldDef.getVersion(), oldDef.getDeployId());
                throw ValidationException.of("旧版本 deployId 非数字: " + oldDef.getDeployId());
            }
            flowableClient.getDeploy().remove(removeReq, cascade);
            removed++;
        }
        log.info("清理流程设计旧版本完成: designCode={}, removed={}", design.getDesignCode(), removed);
        return R.ok(removed);
    }

    /** 按 ID 查询流程设计，不存在抛业务异常 */
    private FlowableProcessDesign getDesignOrThrow(Long id) {
        FlowableProcessDesign design = designService.selectById(id);
        if (design == null) {
            throw ValidationException.of("设计不存在");
        }
        return design;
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
