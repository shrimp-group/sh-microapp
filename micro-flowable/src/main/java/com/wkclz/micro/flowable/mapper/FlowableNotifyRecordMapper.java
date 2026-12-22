package com.wkclz.micro.flowable.mapper;

import com.wkclz.micro.flowable.bean.entity.FlowableNotifyRecord;
import com.wkclz.mybatis.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface FlowableNotifyRecordMapper extends BaseMapper<FlowableNotifyRecord> {

    /** 按流程实例 ID + 通知类型 + 目标用户集合查询已有通知记录（批量幂等过滤用） */
    List<FlowableNotifyRecord> selectByProcInsIdAndTypeAndUsers(@Param("procInsId") String procInsId,
                                                                @Param("notifyType") String notifyType,
                                                                @Param("userCodes") List<String> userCodes);

    /** 最近一次催办记录：按通知时间倒序取首条（催办频控用，返回 notifyTime 判断间隔） */
    FlowableNotifyRecord selectLatestUrge(@Param("procInsId") String procInsId, @Param("userCode") String userCode);

    /** 催办频控刷新：超间隔重复催办撞唯一索引后按 id 刷新通知时间（旁路记录不走乐观锁，update_time 由 DB ON UPDATE 维护） */
    int updateNotifyTime(@Param("id") Long id, @Param("notifyTime") LocalDateTime notifyTime);
}
