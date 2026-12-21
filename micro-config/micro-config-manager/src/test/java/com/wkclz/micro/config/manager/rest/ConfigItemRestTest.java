package com.wkclz.micro.config.manager.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.micro.config.manager.bean.req.ConfigItemCreateReq;
import com.wkclz.micro.config.manager.bean.req.ConfigItemPageReq;
import com.wkclz.micro.config.manager.bean.req.ConfigItemRemoveReq;
import com.wkclz.micro.config.manager.bean.req.ConfigItemUpdateReq;
import com.wkclz.micro.config.manager.bean.resp.ConfigItemCreateResp;
import com.wkclz.micro.config.manager.bean.resp.ConfigItemPageResp;
import com.wkclz.micro.config.manager.service.ConfigItemService;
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
 * 配置项 REST 层单元测试：standalone MockMvc + mock Service，验证 6 个端点中 item 相关 5 个的参数绑定与校验失败
 */
@ExtendWith(MockitoExtension.class)
class ConfigItemRestTest {

    private static final String PREFIX = "/micro-config/item";

    @Mock
    private ConfigItemService configItemService;

    @InjectMocks
    private ConfigItemRest rest;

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
        ConfigItemPageResp resp = new ConfigItemPageResp();
        resp.setId(1L);
        resp.setConfigKey("greeting.name");
        when(configItemService.page(any(ConfigItemPageReq.class))).thenReturn(PageData.of(List.of(resp), 1L, 1L, 10L));

        mockMvc.perform(get(PREFIX + "/page")
                .param("current", "1").param("size", "10").param("configKey", "greeting"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.total").value(1))
            .andExpect(jsonPath("$.data.records[0].configKey").value("greeting.name"));

        ArgumentCaptor<ConfigItemPageReq> captor = ArgumentCaptor.forClass(ConfigItemPageReq.class);
        verify(configItemService).page(captor.capture());
        assertEquals("greeting", captor.getValue().getConfigKey());
        assertEquals(1L, captor.getValue().getCurrent());
        assertEquals(10L, captor.getValue().getSize());
    }

    @Test
    void infoShouldBindId() throws Exception {
        ConfigItemPageResp resp = new ConfigItemPageResp();
        resp.setId(1L);
        resp.setConfigKey("greeting.name");
        when(configItemService.info(1L)).thenReturn(resp);

        mockMvc.perform(get(PREFIX + "/info").param("id", "1"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.configKey").value("greeting.name"));

        verify(configItemService).info(1L);
    }

    @Test
    void infoShouldRejectMissingId() throws Exception {
        mockMvc.perform(get(PREFIX + "/info"))
            .andExpect(status().isBadRequest());

        verify(configItemService, never()).info(any());
    }

    @Test
    void createShouldBindBodyAndReturnIdAndKey() throws Exception {
        ConfigItemCreateResp resp = new ConfigItemCreateResp();
        resp.setId(7L);
        resp.setConfigKey("greeting.name");
        when(configItemService.create(any(ConfigItemCreateReq.class))).thenReturn(resp);

        mockMvc.perform(post(PREFIX + "/create")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("{'configKey':'greeting.name','configValue':'hello','configType':'STRING','nullable':1,"
                    + "'verifyRegex':'^[a-z]+$','verifyFun':'#value.length() > 0','description':'问候','sort':2,'remark':'r'}")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.id").value(7))
            .andExpect(jsonPath("$.data.configKey").value("greeting.name"));

        ArgumentCaptor<ConfigItemCreateReq> captor = ArgumentCaptor.forClass(ConfigItemCreateReq.class);
        verify(configItemService).create(captor.capture());
        assertEquals("greeting.name", captor.getValue().getConfigKey());
        assertEquals("hello", captor.getValue().getConfigValue());
        assertEquals("STRING", captor.getValue().getConfigType());
        assertEquals(1, captor.getValue().getNullable());
        assertEquals("^[a-z]+$", captor.getValue().getVerifyRegex());
        assertEquals("#value.length() > 0", captor.getValue().getVerifyFun());
        assertEquals(2, captor.getValue().getSort());
        assertEquals("r", captor.getValue().getRemark());
    }

    @Test
    void createShouldRejectMissingKey() throws Exception {
        mockMvc.perform(post(PREFIX + "/create")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("{'configValue':'hello'}")))
            .andExpect(status().isBadRequest());

        verify(configItemService, never()).create(any());
    }

    @Test
    void updateShouldBindBodyAndReturnOk() throws Exception {
        mockMvc.perform(post(PREFIX + "/update")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("{'id':1,'version':3,'configValue':'new','configType':'STRING'}")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data").doesNotExist());

        ArgumentCaptor<ConfigItemUpdateReq> captor = ArgumentCaptor.forClass(ConfigItemUpdateReq.class);
        verify(configItemService).update(captor.capture());
        assertEquals(1L, captor.getValue().getId());
        assertEquals(3, captor.getValue().getVersion());
        assertEquals("new", captor.getValue().getConfigValue());
    }

    @Test
    void updateShouldRejectMissingVersion() throws Exception {
        mockMvc.perform(post(PREFIX + "/update")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("{'id':1,'configValue':'new'}")))
            .andExpect(status().isBadRequest());

        verify(configItemService, never()).update(any());
    }

    @Test
    void removeShouldBindId() throws Exception {
        mockMvc.perform(post(PREFIX + "/remove")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("{'id':1}")))
            .andExpect(status().isOk());

        ArgumentCaptor<ConfigItemRemoveReq> captor = ArgumentCaptor.forClass(ConfigItemRemoveReq.class);
        verify(configItemService).remove(captor.capture());
        assertEquals(1L, captor.getValue().getId());
    }

    @Test
    void removeShouldRejectMissingId() throws Exception {
        mockMvc.perform(post(PREFIX + "/remove")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isBadRequest());

        verify(configItemService, never()).remove(any());
    }

}
