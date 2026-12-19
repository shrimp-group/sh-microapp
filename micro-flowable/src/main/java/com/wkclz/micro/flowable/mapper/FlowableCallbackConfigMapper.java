package com.wkclz.micro.flowable.mapper;

import com.wkclz.micro.flowable.bean.entity.FlowableCallbackConfig;
import com.wkclz.mybatis.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface FlowableCallbackConfigMapper extends BaseMapper<FlowableCallbackConfig> {

    /** 回调配置分页：processCode 必填 + nodeKey/eventType/enabled 可选过滤，按 id 降序 */
    List<FlowableCallbackConfig> getPage(FlowableCallbackConfig query);
}
