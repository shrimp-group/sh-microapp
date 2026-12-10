package com.wkclz.micro.flowable.service;

import com.wkclz.micro.flowable.bean.entity.FlowableProcessVersion;
import com.wkclz.micro.flowable.bean.enums.ProcessVersionStatus;
import com.wkclz.micro.flowable.mapper.FlowableProcessVersionMapper;
import com.wkclz.mybatis.service.BaseService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Slf4j
@Service
public class FlowableProcessVersionService extends BaseService<FlowableProcessVersion, FlowableProcessVersionMapper> {

    /** 查询流程全部版本，按版本号降序 */
    public List<FlowableProcessVersion> listByProcessCode(String processCode) {
        FlowableProcessVersion param = new FlowableProcessVersion();
        param.setProcessCode(processCode);
        List<FlowableProcessVersion> versions = new ArrayList<>(selectByEntity(param));
        versions.sort(Comparator.comparing(FlowableProcessVersion::getProcessVersion).reversed());
        return versions;
    }

    /** 按版本号查询版本行，不存在返回 null */
    public FlowableProcessVersion selectByProcessCodeAndVersion(String processCode, Integer processVersion) {
        FlowableProcessVersion param = new FlowableProcessVersion();
        param.setProcessCode(processCode);
        param.setProcessVersion(processVersion);
        return selectOneByEntity(param);
    }

    /** 查询草稿版本行（status=DRAFT），无草稿返回 null */
    public FlowableProcessVersion selectDraft(String processCode) {
        FlowableProcessVersion param = new FlowableProcessVersion();
        param.setProcessCode(processCode);
        param.setStatus(ProcessVersionStatus.DRAFT.name());
        return selectOneByEntity(param);
    }

    /** 查询最新已发布版本行（status != DRAFT 中版本号最大者），从未发布返回 null */
    public FlowableProcessVersion selectLatestPublished(String processCode) {
        return listByProcessCode(processCode).stream()
                .filter(v -> !ProcessVersionStatus.DRAFT.name().equals(v.getStatus()))
                .findFirst()
                .orElse(null);
    }

    /**
     * 计算下一草稿版本号 = 该流程最大已占用版本号 + 1（无任何版本时为 1）；
     * 版本号创建时一次性分配，全生命周期不变
     */
    public int nextDraftVersion(String processCode) {
        return listByProcessCode(processCode).stream()
                .mapToInt(FlowableProcessVersion::getProcessVersion)
                .max()
                .orElse(0) + 1;
    }

    /** 删除流程全部版本行（流程删除时级联） */
    public void deleteByProcessCode(String processCode) {
        log.info("删除流程全部版本行: processCode={}", processCode);
        List<FlowableProcessVersion> versions = listByProcessCode(processCode);
        if (versions.isEmpty()) {
            return;
        }
        FlowableProcessVersion delParam = new FlowableProcessVersion();
        delParam.setIds(versions.stream().map(FlowableProcessVersion::getId).toList());
        deleteByIds(delParam);
    }
}
