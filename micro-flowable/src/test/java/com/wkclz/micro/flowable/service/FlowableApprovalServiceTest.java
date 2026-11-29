package com.wkclz.micro.flowable.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * 审批意见服务实例化测试：Bean 继承 BaseService 泛型 CRUD，无自有逻辑
 */
class FlowableApprovalServiceTest {

    @Test
    void serviceShouldInstantiate() {
        FlowableApprovalService service = new FlowableApprovalService();
        assertNotNull(service);
    }
}
