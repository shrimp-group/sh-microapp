package com.wkclz.micro.msg.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.msg.bean.entity.MsgTemplate;
import com.wkclz.micro.msg.bean.req.MsgTemplateCreateReq;
import com.wkclz.micro.msg.bean.req.MsgTemplateInfoReq;
import com.wkclz.micro.msg.bean.req.MsgTemplatePageReq;
import com.wkclz.micro.msg.bean.req.MsgTemplateUpdateReq;
import com.wkclz.micro.msg.bean.resp.MsgTemplatePageResp;
import com.wkclz.micro.msg.bean.resp.MsgTemplateResp;
import com.wkclz.micro.msg.service.MsgTemplateService;
import com.wkclz.web.bean.RemoveReq;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 消息模板管理端 REST 单元测试（mock Service，验证参数转发与 Resp 组装）
 */
@ExtendWith(MockitoExtension.class)
class ManagerMsgTemplateRestTest {

    @Mock
    private MsgTemplateService msgTemplateService;

    @InjectMocks
    private ManagerMsgTemplateRest rest;

    private PageData<MsgTemplate> templatePage() {
        MsgTemplate template = new MsgTemplate();
        template.setTemplateCode("T1");
        template.setTemplateName("name");
        template.setTitle("title");
        return PageData.of(List.of(template), 1L, 1L, 10L);
    }

    @Test
    void msgTemplatePageShouldConvertPageData() {
        MsgTemplatePageReq req = new MsgTemplatePageReq();
        req.setCurrent(1L);
        req.setSize(10L);
        req.setTitle("title");
        when(msgTemplateService.selectPage(any(MsgTemplate.class))).thenReturn(templatePage());

        R<PageData<MsgTemplatePageResp>> result = rest.msgTemplatePage(req);

        assertEquals(1, result.getData().getRecords().size());
        assertEquals("T1", result.getData().getRecords().get(0).getTemplateCode());
        ArgumentCaptor<MsgTemplate> captor = ArgumentCaptor.forClass(MsgTemplate.class);
        verify(msgTemplateService).selectPage(captor.capture());
        assertEquals("title", captor.getValue().getTitle());
    }

    @Test
    void msgTemplateInfoShouldReturnErrorWhenNotFound() {
        MsgTemplateInfoReq req = new MsgTemplateInfoReq();
        req.setId(9L);
        when(msgTemplateService.selectById(9L)).thenReturn(null);

        R<MsgTemplateResp> result = rest.msgTemplateInfo(req);

        assertNull(result.getData());
    }

    @Test
    void msgTemplateInfoShouldReturnRespWhenFound() {
        MsgTemplateInfoReq req = new MsgTemplateInfoReq();
        req.setId(1L);
        MsgTemplate template = new MsgTemplate();
        template.setTemplateCode("T1");
        template.setTitle("title");
        when(msgTemplateService.selectById(1L)).thenReturn(template);

        R<MsgTemplateResp> result = rest.msgTemplateInfo(req);

        assertEquals("T1", result.getData().getTemplateCode());
        assertEquals("title", result.getData().getTitle());
    }

    @Test
    void msgTemplateCreateShouldConvertAndReturnResp() {
        MsgTemplateCreateReq req = new MsgTemplateCreateReq();
        req.setTemplateCode("T1");
        req.setTemplateName("name");
        req.setTitle("title");
        req.setContent("content");
        when(msgTemplateService.create(any(MsgTemplate.class))).thenAnswer(invocation -> invocation.getArgument(0));

        R<MsgTemplateResp> result = rest.msgTemplateCreate(req);

        assertEquals("T1", result.getData().getTemplateCode());
        assertEquals("content", result.getData().getContent());
        ArgumentCaptor<MsgTemplate> captor = ArgumentCaptor.forClass(MsgTemplate.class);
        verify(msgTemplateService).create(captor.capture());
        assertEquals("name", captor.getValue().getTemplateName());
    }

    @Test
    void msgTemplateUpdateShouldConvertAndReturnResp() {
        MsgTemplateUpdateReq req = new MsgTemplateUpdateReq();
        req.setId(1L);
        req.setTemplateCode("T1");
        req.setTitle("title");
        when(msgTemplateService.update(any(MsgTemplate.class))).thenAnswer(invocation -> invocation.getArgument(0));

        R<MsgTemplateResp> result = rest.msgTemplateUpdate(req);

        assertEquals("T1", result.getData().getTemplateCode());
        ArgumentCaptor<MsgTemplate> captor = ArgumentCaptor.forClass(MsgTemplate.class);
        verify(msgTemplateService).update(captor.capture());
        assertEquals(1L, captor.getValue().getId());
    }

    @Test
    void msgTemplateRemoveShouldDelegateDeleteById() {
        RemoveReq req = new RemoveReq();
        req.setId(1L);

        R<Integer> result = rest.msgTemplateRemove(req);

        assertEquals(1, result.getData());
        ArgumentCaptor<MsgTemplate> captor = ArgumentCaptor.forClass(MsgTemplate.class);
        verify(msgTemplateService).deleteById(captor.capture());
        assertEquals(1L, captor.getValue().getId());
    }

}
