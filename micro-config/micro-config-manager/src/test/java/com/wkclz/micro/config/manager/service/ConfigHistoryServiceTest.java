package com.wkclz.micro.config.manager.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.micro.config.manager.bean.entity.ConfigHistory;
import com.wkclz.micro.config.manager.bean.req.ConfigHistoryPageReq;
import com.wkclz.micro.config.manager.bean.resp.ConfigHistoryPageResp;
import com.wkclz.micro.config.manager.mapper.ConfigHistoryMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

/**
 * 变更历史服务单元测试（纯 Mockito，不依赖 Spring 上下文）
 */
@ExtendWith(MockitoExtension.class)
class ConfigHistoryServiceTest {

    @Mock
    private ConfigHistoryMapper mapper;

    private ConfigHistoryService service;

    @BeforeEach
    void setUp() {
        service = new ConfigHistoryService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
    }

    @Test
    void pageShouldMapRecords() {
        // 按 config_key 精确查询，时间倒序由 SQL 保证，此处验证条件透传与 Resp 装配
        ConfigHistory history = new ConfigHistory();
        history.setId(1L);
        history.setConfigKey("greeting.name");
        history.setOldValue("old");
        history.setNewValue("new");
        history.setAction("UPDATE");
        history.setCreateBy("wangkaicun");
        history.setCreateTime(LocalDateTime.of(2026, 12, 20, 10, 0));
        Page<ConfigHistory> page = new Page<>(1, 10);
        page.setTotal(1);
        page.add(history);
        when(mapper.selectPageList("greeting.name")).thenReturn(page);

        ConfigHistoryPageReq req = new ConfigHistoryPageReq();
        req.setCurrent(1L);
        req.setSize(10L);
        req.setConfigKey("greeting.name");

        PageData<ConfigHistoryPageResp> result = service.page(req);

        assertEquals(1, result.getTotal());
        ConfigHistoryPageResp resp = result.getRecords().get(0);
        assertEquals("greeting.name", resp.getConfigKey());
        assertEquals("old", resp.getOldValue());
        assertEquals("new", resp.getNewValue());
        assertEquals("UPDATE", resp.getAction());
        assertEquals("wangkaicun", resp.getCreateBy());
        assertEquals(LocalDateTime.of(2026, 12, 20, 10, 0), resp.getCreateTime());
    }

}
