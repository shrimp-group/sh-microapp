package com.wkclz.micro.flowable.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.micro.flowable.bean.entity.FlowableApply;
import com.wkclz.micro.flowable.bean.resp.ApplyInfoResp;
import com.wkclz.micro.flowable.bean.resp.ApplyPageResp;
import com.wkclz.micro.flowable.mapper.FlowableApplyMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 流程申请服务单元测试（纯 Mockito）
 * 覆盖：分页、详情、按流程实例/申请单号批量查询的空参短路、状态乐观锁更新
 */
@ExtendWith(MockitoExtension.class)
class FlowableApplyServiceTest {

    @Mock
    private FlowableApplyMapper mapper;

    private FlowableApplyService service;

    @BeforeEach
    void setUp() {
        // BaseService 泛型 mapper 字段 @InjectMocks 注入不了，手动反射注入
        service = new FlowableApplyService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
    }

    @Test
    void getApplyPageShouldWrapPageHelperPage() {
        Page<ApplyPageResp> page = new Page<>();
        page.add(new ApplyPageResp());
        page.setTotal(1);
        doReturn(page).when(mapper).getApplyPage(any(FlowableApply.class));

        PageData<ApplyPageResp> data = service.getApplyPage(new FlowableApply());

        assertEquals(1, data.getRecords().size());
        assertEquals(1L, data.getTotal());
    }

    @Test
    void selectInfoByIdShouldDelegateToMapper() {
        ApplyInfoResp resp = new ApplyInfoResp();
        when(mapper.selectInfoById(5L)).thenReturn(resp);

        assertSame(resp, service.selectInfoById(5L));
    }

    @Test
    void selectByProcInsIdWithProcessShouldShortCircuitOnBlank() {
        assertNull(service.selectByProcInsIdWithProcess(null));
        assertNull(service.selectByProcInsIdWithProcess(""));
    }

    @Test
    void selectByProcInsIdWithProcessShouldDelegate() {
        ApplyPageResp resp = new ApplyPageResp();
        resp.setProcInsId("PI1");
        when(mapper.selectByProcInsIdWithProcess("PI1")).thenReturn(resp);

        assertSame(resp, service.selectByProcInsIdWithProcess("PI1"));
    }

    @Test
    void selectByProcInsIdsWithProcessShouldShortCircuitOnBlank() {
        assertTrue(service.selectByProcInsIdsWithProcess(null).isEmpty());
        assertTrue(service.selectByProcInsIdsWithProcess(List.of()).isEmpty());
    }

    @Test
    void selectByProcInsIdsWithProcessShouldDelegate() {
        when(mapper.selectByProcInsIdsWithProcess(anyCollection())).thenReturn(List.of(new ApplyPageResp()));

        assertEquals(1, service.selectByProcInsIdsWithProcess(List.of("PI1")).size());
    }

    @Test
    void selectByApplyCodesShouldShortCircuitOnBlank() {
        assertTrue(service.selectByApplyCodes((Collection<String>) null).isEmpty());
        assertTrue(service.selectByApplyCodes(List.of()).isEmpty());
    }

    @Test
    void selectByApplyCodesShouldDelegate() {
        when(mapper.selectByApplyCodes(anyCollection())).thenReturn(List.of(new FlowableApply()));

        assertEquals(1, service.selectByApplyCodes(List.of("apply_1")).size());
    }

    @Test
    void selectByProcInsIdShouldShortCircuitOnBlank() {
        assertNull(service.selectByProcInsId(null));
        assertNull(service.selectByProcInsId(""));
    }

    @Test
    void selectByProcInsIdShouldDelegate() {
        FlowableApply apply = new FlowableApply();
        apply.setProcInsId("PI1");
        when(mapper.selectOneByEntity(any(FlowableApply.class))).thenReturn(apply);

        FlowableApply result = service.selectByProcInsId("PI1");

        assertSame(apply, result);
        verify(mapper).selectOneByEntity(any(FlowableApply.class));
    }

    @Test
    void updateStatusByProcInsIdShouldReturnNullWhenApplyMissing() {
        when(mapper.selectOneByEntity(any(FlowableApply.class))).thenReturn(null);

        assertNull(service.updateStatusByProcInsId("PI1", "APPROVED"));
    }

    @Test
    void updateStatusByProcInsIdShouldUpdateWithOptimisticLock() {
        FlowableApply apply = new FlowableApply();
        apply.setId(9L);
        apply.setVersion(3);
        apply.setProcInsId("PI1");
        when(mapper.selectOneByEntity(any(FlowableApply.class))).thenReturn(apply);
        when(mapper.updateByIdSelective(any(FlowableApply.class))).thenReturn(1);

        FlowableApply result = service.updateStatusByProcInsId("PI1", "WITHDRAWN");

        assertNotNull(result);
        // 更新实体携带主键、乐观锁版本与新状态
        verify(mapper).updateByIdSelective(argThat(update ->
                Long.valueOf(9L).equals(update.getId())
                        && Integer.valueOf(3).equals(update.getVersion())
                        && "WITHDRAWN".equals(update.getStatus())));
    }
}
