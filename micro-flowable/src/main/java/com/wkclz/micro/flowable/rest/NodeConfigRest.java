package com.wkclz.micro.flowable.rest;

import com.wkclz.core.base.R;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.flowable.bean.enums.EmptyAssigneeStrategy;
import com.wkclz.micro.flowable.bean.entity.FlowableNodeConfig;
import com.wkclz.micro.flowable.bean.entity.FlowableProcessVersion;
import com.wkclz.micro.flowable.bean.enums.ApproveStrategy;
import com.wkclz.micro.flowable.bean.req.NodeListReq;
import com.wkclz.micro.flowable.bean.req.NodeUpdateReq;
import com.wkclz.micro.flowable.bean.resp.NodeConfigResp;
import com.wkclz.micro.flowable.service.FlowableNodeConfigService;
import com.wkclz.micro.flowable.service.FlowableProcessVersionService;
import com.wkclz.tool.utils.BeanUtil;
import com.wkclz.web.bean.IdReq;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@Tag(name = "2.管理端-节点配置", description = "节点配置管理接口")
@RestController
@RequestMapping(Route.PREFIX)
@Validated
public class NodeConfigRest {

    @Resource
    private FlowableNodeConfigService nodeConfigService;
    @Resource
    private FlowableProcessVersionService versionService;

    @Operation(summary = "1.节点配置-列表", description = "按 processCode + processVersion 查询；缺省版本时草稿优先，无草稿取最新已发布")
    @GetMapping(Route.ADMIN_NODE_LIST)
    public R<List<NodeConfigResp>> list(@Valid NodeListReq req) {
        log.info("查询节点配置列表: processCode={}, processVersion={}", req.getProcessCode(), req.getProcessVersion());
        Integer processVersion = req.getProcessVersion();
        if (processVersion == null) {
            FlowableProcessVersion draft = versionService.selectDraft(req.getProcessCode());
            draft = draft != null ? draft : versionService.selectLatestPublished(req.getProcessCode());
            if (draft == null) {
                return R.ok(List.of());
            }
            processVersion = draft.getProcessVersion();
        }
        List<FlowableNodeConfig> nodes = nodeConfigService.selectByProcessCodeAndVersion(req.getProcessCode(), processVersion);
        return R.ok(BeanUtil.cp(nodes, NodeConfigResp.class));
    }

    @Operation(summary = "2.节点配置-详情")
    @GetMapping(Route.ADMIN_NODE_INFO)
    public R<NodeConfigResp> info(@Valid IdReq req) {
        FlowableNodeConfig node = nodeConfigService.selectById(req.getId());
        if (node == null) {
            throw ValidationException.of("节点配置不存在");
        }
        return R.ok(BeanUtil.cp(node, NodeConfigResp.class));
    }

    @Operation(summary = "3.节点配置-修改")
    @PostMapping(Route.ADMIN_NODE_UPDATE)
    public R<Integer> update(@Valid @RequestBody NodeUpdateReq req) {
        log.info("更新节点配置: id={}", req.getId());
        FlowableNodeConfig node = nodeConfigService.selectById(req.getId());
        if (node == null) {
            throw ValidationException.of("节点配置不存在");
        }
        FlowableNodeConfig update = new FlowableNodeConfig();
        update.setId(req.getId());
        update.setVersion(req.getVersion());
        if (req.getAssigneeType() != null) { update.setAssigneeType(req.getAssigneeType()); }
        if (req.getAssigneeValue() != null) { update.setAssigneeValue(req.getAssigneeValue()); }
        if (req.getEmptyAssigneeStrategy() != null) {
            try {
                EmptyAssigneeStrategy.valueOf(req.getEmptyAssigneeStrategy());
            } catch (IllegalArgumentException e) {
                throw ValidationException.of("未知空审批人策略: " + req.getEmptyAssigneeStrategy());
            }
            update.setEmptyAssigneeStrategy(req.getEmptyAssigneeStrategy());
        }
        if (req.getApproveStrategy() != null) {
            try {
                ApproveStrategy.valueOf(req.getApproveStrategy());
            } catch (IllegalArgumentException e) {
                throw ValidationException.of("未知审批策略: " + req.getApproveStrategy());
            }
            update.setApproveStrategy(req.getApproveStrategy());
        }
        if (req.getApproveRatio() != null) { update.setApproveRatio(req.getApproveRatio()); }
        if (req.getAllowSelfSelect() != null) { update.setAllowSelfSelect(req.getAllowSelfSelect() != 0 ? 1 : 0); }
        if (req.getFormFields() != null) { update.setFormFields(req.getFormFields()); }
        int rows = nodeConfigService.updateByIdSelective(update);
        if (rows == 0) {
            log.warn("节点配置更新乐观锁冲突: id={}, version={}", req.getId(), req.getVersion());
            throw ValidationException.of("配置已被他人修改，请刷新后重试");
        }
        return R.ok(rows);
    }
}
