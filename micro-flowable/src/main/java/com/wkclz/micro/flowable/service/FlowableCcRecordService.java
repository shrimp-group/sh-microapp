package com.wkclz.micro.flowable.service;

import com.wkclz.core.base.PageData;
import com.wkclz.micro.flowable.bean.entity.FlowableCcRecord;
import com.wkclz.micro.flowable.bean.resp.CcRecordPageResp;
import com.wkclz.micro.flowable.mapper.FlowableCcRecordMapper;
import com.wkclz.mybatis.helper.PageQuery;
import com.wkclz.mybatis.service.BaseService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
public class FlowableCcRecordService extends BaseService<FlowableCcRecord, FlowableCcRecordMapper> {

    /** 我的抄送分页：按被抄送人（Rest 层强制当前用户）+ 已读状态 + 关键字过滤，JOIN 回填流程名称/摘要/发起人/申请状态 */
    public PageData<CcRecordPageResp> getMyCcPage(FlowableCcRecord query, String keyword) {
        log.info("我的抄送分页查询: ccUser={}, readFlag={}, keyword={}", query.getCcUser(), query.getReadFlag(), keyword);
        // 显式声明 lambda 入参类型：避免重载推断将返回 List<T> 约束为 List<FlowableCcRecord>
        return PageQuery.page(query, (FlowableCcRecord q) -> mapper.getMyCcList(q, keyword));
    }

    /** 单条抄送详情：按 ID + 被抄送人（Rest 层强制当前用户）查询，命中即顺带标记已读（幂等，已读重复读取更新 0 行），未命中返回 null */
    public CcRecordPageResp ccInfo(Long id, String ccUser) {
        log.info("抄送详情查询: id={}, ccUser={}", id, ccUser);
        CcRecordPageResp info = mapper.getInfoById(id, ccUser);
        if (info != null && info.getReadFlag() != 1) {
            markRead(List.of(id), ccUser, LocalDateTime.now());
        }
        return info;
    }

    /** 按流程实例 ID 与节点 key 集合查询已有抄送记录（幂等过滤用），入参为空返回空列表 */
    public List<FlowableCcRecord> selectByProcInsIdAndNodeKeys(String procInsId, List<String> nodeKeys) {
        if (procInsId == null || procInsId.isEmpty() || nodeKeys == null || nodeKeys.isEmpty()) {
            return List.of();
        }
        return mapper.selectByProcInsIdAndNodeKeys(procInsId, nodeKeys);
    }

    /** 标记已读（仅本人未读记录生效，read_flag=0 条件保证幂等），返回更新行数 */
    public int markRead(List<Long> ids, String ccUser, LocalDateTime readTime) {
        log.info("标记抄送已读: ccUser={}, ids={}", ccUser, ids);
        Integer updated = mapper.markRead(ids, ccUser, readTime);
        return updated == null ? 0 : updated;
    }
}
