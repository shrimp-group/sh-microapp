package com.wkclz.micro.flowable.mapper;

import com.wkclz.micro.flowable.bean.entity.FlowableProcess;
import com.wkclz.micro.flowable.bean.req.ProcessPageReq;
import com.wkclz.micro.flowable.bean.resp.ProcessPageResp;
import com.wkclz.mybatis.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface FlowableProcessMapper extends BaseMapper<FlowableProcess> {
    List<ProcessPageResp> getProcessPage(ProcessPageReq req);
}
