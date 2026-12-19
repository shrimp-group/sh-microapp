package com.wkclz.micro.flowable.mapper;

import com.wkclz.micro.flowable.bean.entity.FlowableCcRecord;
import com.wkclz.micro.flowable.bean.resp.CcRecordPageResp;
import com.wkclz.mybatis.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface FlowableCcRecordMapper extends BaseMapper<FlowableCcRecord> {

    /**
     * 我的抄送分页：按被抄送人精确 + 已读状态 + 关键字（流程名称/单据摘要）模糊过滤，
     * JOIN 申请单/流程表回填流程名称/单据摘要/发起人/申请状态，按 id 降序
     */
    List<CcRecordPageResp> getMyCcList(@Param("query") FlowableCcRecord query, @Param("keyword") String keyword);

    /** 单条抄送详情：按 ID + 被抄送人查询（JOIN 回填同 getMyCcList），未命中返回 null */
    CcRecordPageResp getInfoById(@Param("id") Long id, @Param("ccUser") String ccUser);

    /** 按流程实例 ID 与节点 key 集合查询已有抄送记录（幂等过滤用） */
    List<FlowableCcRecord> selectByProcInsIdAndNodeKeys(@Param("procInsId") String procInsId, @Param("nodeKeys") List<String> nodeKeys);

    /** 标记已读：仅本人未读记录生效（read_flag=0 条件保证幂等），返回更新行数 */
    Integer markRead(@Param("ids") List<Long> ids, @Param("ccUser") String ccUser, @Param("readTime") LocalDateTime readTime);
}
