package com.wkclz.micro.dag.bean;

import com.wkclz.micro.dag.bean.constant.DagConstants;
import com.wkclz.micro.dag.bean.dto.DagDefModel;
import com.wkclz.micro.dag.bean.dto.EdgeDef;
import com.wkclz.micro.dag.bean.dto.NodeDef;
import com.wkclz.micro.dag.bean.dto.NodeInstanceLeaseDto;
import com.wkclz.micro.dag.bean.dto.NodeParamDef;
import com.wkclz.micro.dag.bean.entity.DagEdge;
import com.wkclz.micro.dag.bean.entity.DagExecutionLog;
import com.wkclz.micro.dag.bean.entity.DagInstance;
import com.wkclz.micro.dag.bean.entity.DagNode;
import com.wkclz.micro.dag.bean.entity.DagNodeInstance;
import com.wkclz.micro.dag.bean.entity.DagProcess;
import com.wkclz.micro.dag.bean.entity.DagProcessVersion;
import com.wkclz.micro.dag.bean.enums.BackoffType;
import com.wkclz.micro.dag.bean.enums.ExecutionEvent;
import com.wkclz.micro.dag.bean.enums.InstanceStatus;
import com.wkclz.micro.dag.bean.enums.NodeCategory;
import com.wkclz.micro.dag.bean.enums.NodeParamType;
import com.wkclz.micro.dag.bean.enums.NodeStatus;
import com.wkclz.micro.dag.bean.enums.NodeType;
import com.wkclz.micro.dag.bean.enums.ProcessStatus;
import com.wkclz.micro.dag.bean.enums.SystemHandler;
import com.wkclz.micro.dag.bean.req.ExpressionPreviewReq;
import com.wkclz.micro.dag.bean.req.InstancePageReq;
import com.wkclz.micro.dag.bean.req.InstanceRerunFromReq;
import com.wkclz.micro.dag.bean.req.LaunchReq;
import com.wkclz.micro.dag.bean.req.NodeInterveneReq;
import com.wkclz.micro.dag.bean.req.ProcessCreateReq;
import com.wkclz.micro.dag.bean.req.ProcessVersionCreateReq;
import com.wkclz.micro.dag.bean.req.ProcessVersionUpdateReq;
import com.wkclz.micro.dag.bean.resp.ExecutionLogResp;
import com.wkclz.micro.dag.bean.resp.ExpressionPreviewResp;
import com.wkclz.micro.dag.bean.resp.HandlerInfoResp;
import com.wkclz.micro.dag.bean.resp.InstanceDagViewResp;
import com.wkclz.micro.dag.bean.resp.InstanceResp;
import com.wkclz.micro.dag.bean.resp.NodeDetailResp;
import com.wkclz.micro.dag.bean.resp.NodeInstanceResp;
import com.wkclz.micro.dag.bean.resp.ProcessCreateResp;
import com.wkclz.micro.dag.bean.resp.ProcessPageResp;
import com.wkclz.micro.dag.bean.resp.ProcessVersionDetailResp;
import com.wkclz.micro.dag.bean.resp.ProcessVersionResp;
import com.wkclz.micro.testsupport.CopyCoverageTestSupport;
import org.junit.jupiter.api.Test;

import java.util.List;

/**
 * bean/ 全量登记 + 手写 copy/copyIfNotNull 通用断言（micro-test-support 反射实现）。
 * 当前实体拷贝统一走 BaseEntity 泛型 copy（无模块级手写拷贝），本测试为防回归登记：
 * 后续任何类新增手写拷贝方法即自动纳入断言，无需改动本测试。
 */
class BeanCopyCoverageTest {

    @Test
    void coverAllBeanCopyMethods() {
        CopyCoverageTestSupport.coverAll(List.of(
            DagConstants.class,
            DagDefModel.class,
            EdgeDef.class,
            NodeDef.class,
            NodeInstanceLeaseDto.class,
            NodeParamDef.class,
            DagEdge.class,
            DagExecutionLog.class,
            DagInstance.class,
            DagNode.class,
            DagNodeInstance.class,
            DagProcess.class,
            DagProcessVersion.class,
            BackoffType.class,
            ExecutionEvent.class,
            InstanceStatus.class,
            NodeCategory.class,
            NodeParamType.class,
            NodeStatus.class,
            NodeType.class,
            ProcessStatus.class,
            SystemHandler.class,
            ExpressionPreviewReq.class,
            InstancePageReq.class,
            InstanceRerunFromReq.class,
            LaunchReq.class,
            NodeInterveneReq.class,
            ProcessCreateReq.class,
            ProcessVersionCreateReq.class,
            ProcessVersionUpdateReq.class,
            ExecutionLogResp.class,
            ExpressionPreviewResp.class,
            HandlerInfoResp.class,
            InstanceDagViewResp.class,
            InstanceResp.class,
            NodeDetailResp.class,
            NodeInstanceResp.class,
            ProcessCreateResp.class,
            ProcessPageResp.class,
            ProcessVersionDetailResp.class,
            ProcessVersionResp.class
        ));
    }
}
