package com.wkclz.micro.flowable.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.micro.flowable.bean.entity.FlowableCcRecord;
import com.wkclz.micro.flowable.bean.resp.CcRecordPageResp;
import com.wkclz.micro.flowable.mapper.FlowableCcRecordMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 抄送记录服务单元测试（纯 Mockito）
 * 覆盖：我的抄送分页（PageHelper 包装 + 关键字转发）、幂等查询空参短路、已读标记委托与空值兜底、
 * 详情查询（命中即标记已读 / 未命中不标记）
 */
@ExtendWith(MockitoExtension.class)
class FlowableCcRecordServiceTest {

    @Mock
    private FlowableCcRecordMapper mapper;

    private FlowableCcRecordService service;

    @BeforeEach
    void setUp() {
        // BaseService 泛型 mapper 字段 @InjectMocks 注入不了，手动反射注入
        service = new FlowableCcRecordService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
    }

    @Test
    void getMyCcPageShouldWrapPageHelperPage() {
        Page<CcRecordPageResp> page = new Page<>();
        page.add(new CcRecordPageResp());
        page.setTotal(1);
        doReturn(page).when(mapper).getMyCcList(any(FlowableCcRecord.class), eq("请假"));

        FlowableCcRecord query = new FlowableCcRecord();
        query.setCcUser("U001");
        PageData<CcRecordPageResp> data = service.getMyCcPage(query, "请假");

        assertEquals(1, data.getRecords().size());
        assertEquals(1L, data.getTotal());
        // 分页参数实体透传 mapper（第一参数为查询实体）
        verify(mapper).getMyCcList(eq(query), eq("请假"));
    }

    @Test
    void selectByProcInsIdAndNodeKeysShouldShortCircuitOnBlank() {
        assertEquals(List.of(), service.selectByProcInsIdAndNodeKeys(null, List.of("cc_1")));
        assertEquals(List.of(), service.selectByProcInsIdAndNodeKeys("", List.of("cc_1")));
        assertEquals(List.of(), service.selectByProcInsIdAndNodeKeys("PI1", null));
        assertEquals(List.of(), service.selectByProcInsIdAndNodeKeys("PI1", List.of()));
        verifyNoInteractions(mapper);
    }

    @Test
    void selectByProcInsIdAndNodeKeysShouldDelegate() {
        when(mapper.selectByProcInsIdAndNodeKeys("PI1", List.of("cc_1"))).thenReturn(List.of(new FlowableCcRecord()));

        assertEquals(1, service.selectByProcInsIdAndNodeKeys("PI1", List.of("cc_1")).size());
    }

    @Test
    void ccInfoShouldQueryAndMarkReadWhenPresent() {
        CcRecordPageResp info = new CcRecordPageResp();
        info.setProcInsId("PI1");
        info.setReadFlag(0);
        when(mapper.getInfoById(5L, "U001")).thenReturn(info);

        CcRecordPageResp result = service.ccInfo(5L, "U001");

        assertEquals("PI1", result.getProcInsId());
        // 查询命中即顺带标记已读（markRead 带 read_flag=0 条件，已读重复读取更新 0 行）
        verify(mapper).markRead(eq(List.of(5L)), eq("U001"), any(LocalDateTime.class));
    }

    @Test
    void ccInfoShouldNotMarkReadWhenInfoAbsent() {
        when(mapper.getInfoById(404L, "U001")).thenReturn(null);

        assertNull(service.ccInfo(404L, "U001"));

        verify(mapper, never()).markRead(anyList(), any(), any());
    }

    @Test
    void markReadShouldDelegateToMapper() {
        LocalDateTime readTime = LocalDateTime.now();
        when(mapper.markRead(List.of(1L, 2L), "U001", readTime)).thenReturn(2);

        assertEquals(2, service.markRead(List.of(1L, 2L), "U001", readTime));
    }

    @Test
    void markReadShouldReturnZeroWhenMapperReturnsNull() {
        when(mapper.markRead(anyList(), eq("U001"), any())).thenReturn(null);

        assertEquals(0, service.markRead(List.of(1L), "U001", LocalDateTime.now()));
    }
}
