package com.wkclz.micro.flowable.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.micro.flowable.bean.entity.FlowableErrorLog;
import com.wkclz.micro.flowable.mapper.FlowableErrorLogMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;

/**
 * 异常日志服务单元测试（纯 Mockito）
 * 覆盖：分页查询（PageHelper Page 包装）
 */
@ExtendWith(MockitoExtension.class)
class FlowableErrorLogServiceTest {

    @Mock
    private FlowableErrorLogMapper mapper;

    private FlowableErrorLogService service;

    @BeforeEach
    void setUp() {
        // BaseService 泛型 mapper 字段 @InjectMocks 注入不了，手动反射注入
        service = new FlowableErrorLogService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
    }

    @Test
    void getErrorLogPageShouldWrapPageHelperPage() {
        FlowableErrorLog row = new FlowableErrorLog();
        Page<FlowableErrorLog> page = new Page<>();
        page.add(row);
        page.setTotal(1);
        doReturn(page).when(mapper).getErrorLogPage(any(FlowableErrorLog.class));

        PageData<FlowableErrorLog> data = service.getErrorLogPage(new FlowableErrorLog());

        assertEquals(1, data.getRecords().size());
        assertSame(row, data.getRecords().get(0));
        assertEquals(1L, data.getTotal());
        verify(mapper).getErrorLogPage(any(FlowableErrorLog.class));
    }
}
