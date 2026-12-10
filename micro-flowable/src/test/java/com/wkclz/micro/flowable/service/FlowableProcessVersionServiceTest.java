package com.wkclz.micro.flowable.service;

import com.wkclz.micro.flowable.bean.entity.FlowableProcessVersion;
import com.wkclz.micro.flowable.mapper.FlowableProcessVersionMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 流程版本服务单元测试（纯 Mockito）
 * 覆盖：版本列表降序、草稿查询、最新已发布查询、下一草稿版本号计算、级联删除
 */
@ExtendWith(MockitoExtension.class)
class FlowableProcessVersionServiceTest {

    @Mock
    private FlowableProcessVersionMapper mapper;

    private FlowableProcessVersionService service;

    @BeforeEach
    void setUp() {
        service = new FlowableProcessVersionService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
    }

    private FlowableProcessVersion version(long id, int no, String status) {
        FlowableProcessVersion v = new FlowableProcessVersion();
        v.setId(id);
        v.setProcessCode("flow_1");
        v.setProcessVersion(no);
        v.setStatus(status);
        return v;
    }

    @Test
    void listByProcessCodeShouldSortDesc() {
        when(mapper.selectByEntity(any(FlowableProcessVersion.class))).thenReturn(List.of(
                version(1, 1, "DEPLOYED"), version(3, 3, "DEPLOYED"), version(2, 2, "DISABLED")));

        List<FlowableProcessVersion> list = service.listByProcessCode("flow_1");

        assertEquals(3, list.size());
        assertEquals(3, list.get(0).getProcessVersion());
        assertEquals(2, list.get(1).getProcessVersion());
        assertEquals(1, list.get(2).getProcessVersion());
    }

    @Test
    void selectByProcessCodeAndVersionShouldDelegate() {
        FlowableProcessVersion v = version(1, 2, "DEPLOYED");
        when(mapper.selectOneByEntity(any(FlowableProcessVersion.class))).thenReturn(v);

        assertSame(v, service.selectByProcessCodeAndVersion("flow_1", 2));
    }

    @Test
    void selectDraftShouldDelegate() {
        FlowableProcessVersion draft = version(4, 4, "DRAFT");
        when(mapper.selectOneByEntity(any(FlowableProcessVersion.class))).thenReturn(draft);

        assertSame(draft, service.selectDraft("flow_1"));
    }

    @Test
    void selectLatestPublishedShouldPickMaxNonDraft() {
        when(mapper.selectByEntity(any(FlowableProcessVersion.class))).thenReturn(List.of(
                version(1, 1, "DEPLOYED"), version(4, 4, "DRAFT"), version(2, 2, "DISABLED")));

        FlowableProcessVersion latest = service.selectLatestPublished("flow_1");

        // 草稿不算已发布，取非草稿中版本号最大者
        assertEquals(2, latest.getProcessVersion());
    }

    @Test
    void selectLatestPublishedShouldReturnNullWhenNeverPublished() {
        when(mapper.selectByEntity(any(FlowableProcessVersion.class))).thenReturn(List.of(
                version(4, 4, "DRAFT")));

        assertNull(service.selectLatestPublished("flow_1"));
    }

    @Test
    void nextDraftVersionShouldReturnMaxPlusOne() {
        when(mapper.selectByEntity(any(FlowableProcessVersion.class))).thenReturn(List.of(
                version(1, 1, "DEPLOYED"), version(2, 3, "DEPLOYED")));

        assertEquals(4, service.nextDraftVersion("flow_1"));
    }

    @Test
    void nextDraftVersionShouldReturnOneWhenEmpty() {
        when(mapper.selectByEntity(any(FlowableProcessVersion.class))).thenReturn(List.of());

        assertEquals(1, service.nextDraftVersion("flow_1"));
    }

    @Test
    void deleteByProcessCodeShouldSkipWhenEmpty() {
        when(mapper.selectByEntity(any(FlowableProcessVersion.class))).thenReturn(List.of());

        service.deleteByProcessCode("flow_1");

        verify(mapper, never()).deleteByIdsEntity(any(FlowableProcessVersion.class));
    }

    @Test
    void deleteByProcessCodeShouldDeleteAll() {
        when(mapper.selectByEntity(any(FlowableProcessVersion.class))).thenReturn(List.of(
                version(1, 1, "DEPLOYED"), version(2, 2, "DRAFT")));

        service.deleteByProcessCode("flow_1");

        verify(mapper).deleteByIdsEntity(argThat(param ->
                ((FlowableProcessVersion) param).getIds().equals(List.of(2L, 1L))));
    }
}
