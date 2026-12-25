package com.wkclz.micro.dag.service;

import com.wkclz.core.base.PageData;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.dag.bean.constant.DagConstants;
import com.wkclz.micro.dag.bean.entity.DagProcess;
import com.wkclz.micro.dag.bean.entity.DagProcessVersion;
import com.wkclz.micro.dag.bean.enums.ProcessStatus;
import com.wkclz.micro.dag.bean.req.ProcessCreateReq;
import com.wkclz.micro.dag.bean.req.ProcessVersionCreateReq;
import com.wkclz.micro.dag.bean.resp.ProcessCreateResp;
import com.wkclz.micro.dag.bean.resp.ProcessPageResp;
import com.wkclz.micro.dag.helper.DagVersionHelper;
import com.wkclz.micro.dag.mapper.DagProcessMapper;
import com.wkclz.micro.dag.mapper.DagProcessVersionMapper;
import com.wkclz.mybatis.service.BaseService;
import com.wkclz.redis.helper.RedisIdGenerator;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 流程域：新建流程 / 分页（含版本状态聚合）
 */
@Slf4j
@Service
public class DagProcessService extends BaseService<DagProcess, DagProcessMapper> {

    @Resource
    private RedisIdGenerator idGenerator;
    @Resource
    private DagProcessVersionMapper versionMapper;
    @Resource
    private DagProcessVersionService versionService;

    /** 新建流程：主表插行 + 创建首发草稿（v1）（节点/边/校验由版本域统一处理） */
    @Transactional
    public ProcessCreateResp create(ProcessCreateReq req) {
        log.info("micro-dag: 新建流程 dagName={}", req.getDagName());
        if (StringUtils.isBlank(req.getDagName())) {
            throw ValidationException.of("dagName 不能为空");
        }
        DagProcess process = new DagProcess();
        process.setDagCode(idGenerator.generateBase32IdWithPrefix("dag_"));
        process.setDagName(req.getDagName());
        insert(process);

        ProcessVersionCreateReq versionReq = new ProcessVersionCreateReq();
        versionReq.setDagCode(process.getDagCode());
        versionReq.setDagName(req.getDagName());
        versionReq.setNodes(req.getNodes());
        versionReq.setEdges(req.getEdges());
        Long versionId = versionService.createDraft(versionReq);
        log.info("micro-dag: 流程创建成功 id={} dagCode={} versionId={}", process.getId(), process.getDagCode(), versionId);

        ProcessCreateResp resp = new ProcessCreateResp();
        resp.setId(process.getId());
        resp.setDagCode(process.getDagCode());
        // 首发草稿版本 id：发布接口按版本 id 定位，前端保存草稿后可直接发布
        resp.setVersionId(versionId);
        return resp;
    }

    /** 流程分页：主表分页后按 dagCode 聚合版本状态（EDITING/PUBLISHED），版本聚合为单次 IN 批量查询 */
    public PageData<ProcessPageResp> page(DagProcess query) {
        log.info("micro-dag: 流程分页 dagCode={} dagName={}", query.getDagCode(), query.getDagName());
        PageData<DagProcess> page = selectPage(query);
        List<ProcessPageResp> rows = page.getRecords().stream().map(this::toPageResp).toList();
        aggregateVersionStatus(rows);
        return PageData.convert(page, rows);
    }

    private ProcessPageResp toPageResp(DagProcess p) {
        ProcessPageResp resp = new ProcessPageResp();
        resp.setId(p.getId());
        resp.setDagCode(p.getDagCode());
        resp.setDagName(p.getDagName());
        resp.setUpdateTime(p.getUpdateTime());
        return resp;
    }

    /** 页内 dagCode 单次批量取回版本行后内存聚合：草稿取最大版本号置 EDITING，发布版本取最大版本号置 latest */
    private void aggregateVersionStatus(List<ProcessPageResp> rows) {
        if (rows.isEmpty()) {
            return;
        }
        List<String> dagCodes = rows.stream().map(ProcessPageResp::getDagCode).toList();
        Map<String, List<DagProcessVersion>> versionsByCode = versionMapper.listByDagCodes(dagCodes).stream()
            .collect(Collectors.groupingBy(DagProcessVersion::getDagCode));
        for (ProcessPageResp resp : rows) {
            List<DagProcessVersion> versions = versionsByCode.getOrDefault(resp.getDagCode(), List.of());
            DagProcessVersion draft = DagVersionHelper.maxVersionOf(versions, ProcessStatus.DRAFT.name());
            if (draft != null) {
                resp.setStatus(DagConstants.STATUS_EDITING);
                resp.setDraftId(draft.getId());
            }
            DagProcessVersion published = DagVersionHelper.maxVersionOf(versions, ProcessStatus.PUBLISHED.name());
            if (published != null) {
                resp.setLatestVersion(published.getDagVersion());
                resp.setLatestPublishedId(published.getId());
            }
            // 无草稿：有发布版本或全新流程（连发布版本也没有）均按已发布展示
            if (resp.getStatus() == null) {
                resp.setStatus(DagConstants.STATUS_PUBLISHED);
            }
        }
    }
}
