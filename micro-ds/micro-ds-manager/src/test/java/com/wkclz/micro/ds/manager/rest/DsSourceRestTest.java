package com.wkclz.micro.ds.manager.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.micro.ds.manager.bean.req.DsSourceCreateReq;
import com.wkclz.micro.ds.manager.bean.req.DsSourceInfoReq;
import com.wkclz.micro.ds.manager.bean.req.DsSourcePageReq;
import com.wkclz.micro.ds.manager.bean.req.DsSourceRemoveReq;
import com.wkclz.micro.ds.manager.bean.req.DsSourceTestReq;
import com.wkclz.micro.ds.manager.bean.req.DsSourceUpdateReq;
import com.wkclz.micro.ds.manager.bean.resp.DsSourceCreateResp;
import com.wkclz.micro.ds.manager.bean.resp.DsSourcePageResp;
import com.wkclz.micro.ds.manager.bean.resp.DsSourceTestResp;
import com.wkclz.micro.ds.manager.service.DsConnectionService;
import com.wkclz.micro.ds.manager.service.DsSourceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 数据源维护 REST 层单元测试：standalone MockMvc + mock Service，验证 7 个端点的参数绑定与响应封装
 */
@ExtendWith(MockitoExtension.class)
class DsSourceRestTest {

    private static final String PREFIX = "/micro-ds/source";

    @Mock
    private DsSourceService dsSourceService;
    @Mock
    private DsConnectionService dsConnectionService;

    @InjectMocks
    private DsSourceRest rest;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(rest).build();
    }

    private static String json(String body) {
        return body.replace('\'', '"');
    }

    @Test
    void pageShouldBindQueryAndReturnPageData() throws Exception {
        // 查询参数 keyword/status/readonly 绑定到 Req，分页结果经 R 封装
        DsSourcePageResp resp = new DsSourcePageResp();
        resp.setDsCode("a_db");
        resp.setPooled(true);
        when(dsSourceService.page(any(DsSourcePageReq.class))).thenReturn(PageData.of(List.of(resp), 1L, 1L, 10L));

        mockMvc.perform(get(PREFIX + "/page")
                .param("current", "1").param("size", "10")
                .param("keyword", "kw").param("status", "1").param("readonly", "0"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.total").value(1))
            .andExpect(jsonPath("$.data.records[0].dsCode").value("a_db"))
            .andExpect(jsonPath("$.data.records[0].pooled").value(true));

        ArgumentCaptor<DsSourcePageReq> captor = ArgumentCaptor.forClass(DsSourcePageReq.class);
        verify(dsSourceService).page(captor.capture());
        assertEquals("kw", captor.getValue().getKeyword());
        assertEquals(1, captor.getValue().getStatus());
        assertEquals(0, captor.getValue().getReadonly());
        assertEquals(1L, captor.getValue().getCurrent());
        assertEquals(10L, captor.getValue().getSize());
    }

    @Test
    void infoShouldBindId() throws Exception {
        mockMvc.perform(get(PREFIX + "/info").param("id", "1"))
            .andExpect(status().isOk());

        ArgumentCaptor<DsSourceInfoReq> captor = ArgumentCaptor.forClass(DsSourceInfoReq.class);
        verify(dsSourceService).info(captor.capture());
        assertEquals(1L, captor.getValue().getId());
    }

    @Test
    void infoShouldRejectMissingId() throws Exception {
        // id 为必填：缺少时参数校验失败，不调用 service
        mockMvc.perform(get(PREFIX + "/info"))
            .andExpect(status().isBadRequest());

        verify(dsSourceService, never()).info(any());
    }

    @Test
    void optionsShouldReturnList() throws Exception {
        when(dsSourceService.options()).thenReturn(List.of());

        mockMvc.perform(get(PREFIX + "/options"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data").isArray());

        verify(dsSourceService).options();
    }

    @Test
    void createShouldBindBodyAndReturnIdAndCode() throws Exception {
        // 表单 JSON（含 connectParams 数组）绑定到 Req，响应为 {id, dsCode}
        DsSourceCreateResp resp = new DsSourceCreateResp();
        resp.setId(7L);
        resp.setDsCode("ds_abc123");
        when(dsSourceService.create(any(DsSourceCreateReq.class))).thenReturn(resp);

        mockMvc.perform(post(PREFIX + "/create")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("{'dsName':'订单库','host':'127.0.0.1','port':3306,'databaseName':'order',"
                    + "'username':'root','password':'pwd','readonly':1,"
                    + "'connectParams':[{'key':'useSSL','value':'false'}]}")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.id").value(7))
            .andExpect(jsonPath("$.data.dsCode").value("ds_abc123"));

        ArgumentCaptor<DsSourceCreateReq> captor = ArgumentCaptor.forClass(DsSourceCreateReq.class);
        verify(dsSourceService).create(captor.capture());
        assertEquals("订单库", captor.getValue().getDsName());
        assertEquals("pwd", captor.getValue().getPassword());
        assertEquals("useSSL", captor.getValue().getConnectParams().get(0).getKey());
        assertEquals(1, captor.getValue().getReadonly());
    }

    @Test
    void updateShouldBindBodyAndReturnOk() throws Exception {
        // 修改：id + version + 表单，不含 dsCode；service 返回 void 时 R.data 为空
        mockMvc.perform(post(PREFIX + "/update")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("{'id':1,'version':3,'dsName':'新名称','host':'10.0.0.1','port':3307,"
                    + "'databaseName':'order','username':'root','status':0}")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data").doesNotExist());

        ArgumentCaptor<DsSourceUpdateReq> captor = ArgumentCaptor.forClass(DsSourceUpdateReq.class);
        verify(dsSourceService).update(captor.capture());
        assertEquals(1L, captor.getValue().getId());
        assertEquals(3, captor.getValue().getVersion());
        assertEquals("新名称", captor.getValue().getDsName());
        assertEquals(0, captor.getValue().getStatus());
    }

    @Test
    void updateShouldRejectMissingVersion() throws Exception {
        // version 必填：乐观锁约定由参数校验兜底
        mockMvc.perform(post(PREFIX + "/update")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("{'id':1,'dsName':'新名称'}")))
            .andExpect(status().isBadRequest());

        verify(dsSourceService, never()).update(any());
    }

    @Test
    void removeShouldAcceptIdOrIds() throws Exception {
        when(dsSourceService.remove(any(DsSourceRemoveReq.class))).thenReturn(2);

        mockMvc.perform(post(PREFIX + "/remove")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("{'id':1,'ids':[2]}")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data").value(2));

        ArgumentCaptor<DsSourceRemoveReq> captor = ArgumentCaptor.forClass(DsSourceRemoveReq.class);
        verify(dsSourceService).remove(captor.capture());
        assertEquals(List.of(1L, 2L), captor.getValue().getAllIds());
    }

    @Test
    void removeShouldRejectWhenNoIdProvided() throws Exception {
        // id 与 ids 均缺失：@AtLeastOneNotNull 校验失败
        mockMvc.perform(post(PREFIX + "/remove")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isBadRequest());

        verify(dsSourceService, never()).remove(any());
    }

    @Test
    void testShouldBindBodyAndReturnResult() throws Exception {
        // 仅传 id 的测试连接：后端按 id 取已存配置；响应 success/message/costMs
        DsSourceTestResp resp = new DsSourceTestResp();
        resp.setSuccess(true);
        resp.setMessage("连接成功");
        resp.setCostMs(12L);
        when(dsConnectionService.test(any(DsSourceTestReq.class))).thenReturn(resp);

        mockMvc.perform(post(PREFIX + "/test")
                .contentType(MediaType.APPLICATION_JSON)
                .characterEncoding(StandardCharsets.UTF_8)
                .content(json("{'id':1}")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.success").value(true))
            .andExpect(jsonPath("$.data.message").value("连接成功"))
            .andExpect(jsonPath("$.data.costMs").value(12));

        ArgumentCaptor<DsSourceTestReq> captor = ArgumentCaptor.forClass(DsSourceTestReq.class);
        verify(dsConnectionService).test(captor.capture());
        assertEquals(1L, captor.getValue().getId());
    }

}
