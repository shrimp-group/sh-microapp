package com.wkclz.micro.config.manager.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.micro.config.manager.bean.req.ConfigHistoryPageReq;
import com.wkclz.micro.config.manager.bean.resp.ConfigHistoryPageResp;
import com.wkclz.micro.config.manager.service.ConfigHistoryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 变更历史 REST 层单元测试：standalone MockMvc + mock Service
 */
@ExtendWith(MockitoExtension.class)
class ConfigHistoryRestTest {

    private static final String PREFIX = "/micro-config/history";

    @Mock
    private ConfigHistoryService configHistoryService;

    @InjectMocks
    private ConfigHistoryRest rest;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(rest).build();
    }

    @Test
    void pageShouldBindQueryAndReturnPageData() throws Exception {
        ConfigHistoryPageResp resp = new ConfigHistoryPageResp();
        resp.setConfigKey("greeting.name");
        resp.setAction("CREATE");
        when(configHistoryService.page(any(ConfigHistoryPageReq.class)))
            .thenReturn(PageData.of(List.of(resp), 1L, 1L, 10L));

        mockMvc.perform(get(PREFIX + "/page")
                .param("current", "1").param("size", "10").param("configKey", "greeting.name"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.total").value(1))
            .andExpect(jsonPath("$.data.records[0].configKey").value("greeting.name"))
            .andExpect(jsonPath("$.data.records[0].action").value("CREATE"));

        ArgumentCaptor<ConfigHistoryPageReq> captor = ArgumentCaptor.forClass(ConfigHistoryPageReq.class);
        verify(configHistoryService).page(captor.capture());
        assertEquals("greeting.name", captor.getValue().getConfigKey());
        assertEquals(1L, captor.getValue().getCurrent());
        assertEquals(10L, captor.getValue().getSize());
    }

}
