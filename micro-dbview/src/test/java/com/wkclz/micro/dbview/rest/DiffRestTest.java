package com.wkclz.micro.dbview.rest;

import com.wkclz.micro.dbview.bean.req.SchemaDiffReq;
import com.wkclz.micro.dbview.bean.resp.SchemaDiffResp;
import com.wkclz.micro.dbview.service.DbviewDiffService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

/**
 * 结构对比 REST 单元测试：请求透传
 */
@ExtendWith(MockitoExtension.class)
class DiffRestTest {

    @Mock
    private DbviewDiffService diffService;

    @InjectMocks
    private DiffRest rest;

    @Test
    void diffShouldForwardRequest() {
        SchemaDiffReq req = new SchemaDiffReq();
        SchemaDiffResp resp = new SchemaDiffResp();
        resp.setBaseDesc("base");
        when(diffService.diff(req)).thenReturn(resp);

        assertEquals("base", rest.diff(req).getData().getBaseDesc());
    }
}
