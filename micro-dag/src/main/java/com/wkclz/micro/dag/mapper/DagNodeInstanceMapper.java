package com.wkclz.micro.dag.mapper;

import com.wkclz.micro.dag.bean.dto.NodeInstanceLeaseDto;
import com.wkclz.micro.dag.bean.entity.DagNodeInstance;
import com.wkclz.mybatis.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface DagNodeInstanceMapper extends BaseMapper<DagNodeInstance> {

    /** CAS 领取：PENDING → RUNNING，attempt+1。影响行数=1 才代表领取成功 */
    int casClaim(NodeInstanceLeaseDto lease);

    /** RETRYING 且到期的提升为 PENDING */
    int promoteRetrying(@Param("now") LocalDateTime now);

    /** 租约过期的 RUNNING 重置为 PENDING（故障转移，乐观锁防原实例回写） */
    int reclaimExpiredLease(@Param("now") LocalDateTime now);

    /** 执行器租约续期：仅当前持有者且仍为 RUNNING 时生效 */
    int renewLease(NodeInstanceLeaseDto lease);

    /** 查询租约过期的 RUNNING 节点（回收前先查出以写 LEASE_RECLAIM 日志） */
    List<DagNodeInstance> listExpiredLease(@Param("now") LocalDateTime now);

    /** 幂等辅助：仅当 trace_code 为空时回填（运行期生成的编码） */
    int backfillTraceCode(@Param("instanceCode") String instanceCode, @Param("traceCode") String traceCode);

    /** 批量清空中断标记（重跑前） */
    int clearInterruptFlag(@Param("instanceCode") String instanceCode);

    /** 级联跳过：指定节点批量置 SKIPPED + 跳过原因（SKIP 日志由调用方收集落库） */
    int cascadeSkipNodes(@Param("instanceCode") String instanceCode, @Param("nodeCodes") List<String> nodeCodes,
        @Param("skipReason") String skipReason);

    /** 干预重跑批量重置：指定节点重置 PENDING 并清空执行痕迹，interrupt_flag=0，attempt>0 置清理钩子（无状态过滤） */
    int resetForRerun(@Param("instanceCode") String instanceCode, @Param("nodeCodes") List<String> nodeCodes);

    /** 跳过补救批量重置：指定节点中凭级联原因连锁 SKIPPED 的节点重置 PENDING（不含 interrupt_flag/cleanup_flag） */
    int resetForRescue(@Param("instanceCode") String instanceCode, @Param("nodeCodes") List<String> nodeCodes,
        @Param("cascadeReason") String cascadeReason);

    /** 终止中断：实例内 RUNNING 节点批量置位中断标记 */
    int interruptRunningNodes(@Param("instanceCode") String instanceCode);

    /** 按实例查询（deleted 过滤由拦截器处理） */
    List<DagNodeInstance> listByInstanceCode(@Param("instanceCode") String instanceCode);
}
