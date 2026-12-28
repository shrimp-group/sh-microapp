package com.wkclz.micro.flowable.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.flowable.bean.entity.FlowableCallbackConfig;
import com.wkclz.micro.flowable.bean.enums.CallbackEventType;
import com.wkclz.micro.flowable.bean.req.CallbackConfigCreateReq;
import com.wkclz.micro.flowable.bean.req.CallbackConfigPageReq;
import com.wkclz.micro.flowable.bean.req.CallbackConfigUpdateReq;
import com.wkclz.micro.flowable.bean.resp.CallbackConfigResp;
import com.wkclz.micro.flowable.service.FlowableCallbackConfigService;
import com.wkclz.web.bean.RemoveReq;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 回调配置 REST 单元测试（mock Service）
 * 覆盖：分页（processCode 透传 + 实体转 Resp）、新增/修改（实体转 Resp）、删除委托
 */
@ExtendWith(MockitoExtension.class)
class CallbackConfigRestTest {

    @Mock
    private FlowableCallbackConfigService callbackConfigService;

    @InjectMocks
    private CallbackConfigRest rest;

    @Test
    void pageShouldPassProcessCodeAndConvertToResp() {
        FlowableCallbackConfig config = new FlowableCallbackConfig();
        config.setProcessCode("flow_1");
        config.setCallbackUrl("https://biz.example.com/api");
        config.setCallbackSecret("******");
        config.setEnabled(1);
        when(callbackConfigService.getPage(any(FlowableCallbackConfig.class)))
                .thenReturn(PageData.of(List.of(config), 1L));

        CallbackConfigPageReq req = new CallbackConfigPageReq();
        req.setProcessCode("flow_1");
        R<PageData<CallbackConfigResp>> result = rest.page(req);

        CallbackConfigResp row = result.getData().getRecords().get(0);
        assertEquals("flow_1", row.getProcessCode());
        assertEquals("https://biz.example.com/api", row.getCallbackUrl());
        assertEquals(1, row.getEnabled());
        // 分页 SQL 掩码，Resp 原样透传 6 个 *
        assertEquals("******", row.getCallbackSecret());
        verify(callbackConfigService).getPage(argThat(q -> "flow_1".equals(q.getProcessCode())));
    }

    @Test
    void createShouldConvertEntityToResp() {
        FlowableCallbackConfig config = new FlowableCallbackConfig();
        config.setId(11L);
        config.setProcessCode("flow_1");
        config.setEventType(CallbackEventType.ALL.name());
        when(callbackConfigService.create(any(CallbackConfigCreateReq.class))).thenReturn(config);

        CallbackConfigCreateReq req = new CallbackConfigCreateReq();
        req.setProcessCode("flow_1");
        R<CallbackConfigResp> result = rest.create(req);

        assertEquals(11L, result.getData().getId());
        assertEquals(CallbackEventType.ALL.name(), result.getData().getEventType());
    }

    @Test
    void updateShouldConvertEntityToResp() {
        FlowableCallbackConfig config = new FlowableCallbackConfig();
        config.setId(11L);
        config.setCallbackUrl("https://biz.example.com/api");
        when(callbackConfigService.update(any(CallbackConfigUpdateReq.class))).thenReturn(config);

        CallbackConfigUpdateReq req = new CallbackConfigUpdateReq();
        req.setId(11L);
        req.setVersion(2);
        R<CallbackConfigResp> result = rest.update(req);

        assertEquals("https://biz.example.com/api", result.getData().getCallbackUrl());
        assertNull(result.getData().getCallbackSecret());
    }

    @Test
    void removeShouldDelegateToService() {
        when(callbackConfigService.remove(3L)).thenReturn(1);
        RemoveReq req = new RemoveReq();
        req.setId(3L);

        assertEquals(1, rest.remove(req).getData());

        verify(callbackConfigService).remove(3L);
    }
}
