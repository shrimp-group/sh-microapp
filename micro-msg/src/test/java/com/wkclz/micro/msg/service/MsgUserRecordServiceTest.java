package com.wkclz.micro.msg.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.micro.msg.bean.dto.MsgUserRecordDto;
import com.wkclz.micro.msg.bean.entity.MsgUserRecord;
import com.wkclz.micro.msg.mapper.MsgUserRecordMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 用户消息记录服务单元测试（mockStatic 登录态 + mock Mapper）
 * 覆盖：个人列表/分页、详情查询并计数（空参/不存在/正常）、批量已读（单条/多条/空参）
 */
@ExtendWith(MockitoExtension.class)
class MsgUserRecordServiceTest {

    @Mock
    private MsgUserRecordMapper mapper;

    private MsgUserRecordService service;

    private MockedStatic<IdentityContext> identity;

    @BeforeEach
    void setUp() {
        service = new MsgUserRecordService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
    }

    private void openIdentity() {
        identity = mockStatic(IdentityContext.class);
        identity.when(IdentityContext::getUserCode).thenReturn("U001");
    }

    @AfterEach
    void closeIdentity() {
        if (identity != null) {
            identity.close();
        }
        IdentityContext.clear();
    }

    private Page<MsgUserRecordDto> recordPage() {
        MsgUserRecordDto dto = new MsgUserRecordDto();
        dto.setNoticeNo("N1");
        Page<MsgUserRecordDto> page = new Page<>(1, 10);
        page.addAll(List.of(dto));
        page.setTotal(1);
        return page;
    }

    @Test
    void getPersonalRecordListShouldDelegateToMapper() {
        MsgUserRecordDto query = new MsgUserRecordDto();
        MsgUserRecordDto record = new MsgUserRecordDto();
        record.setNoticeNo("N1");
        when(mapper.getPersonalRecordList(query)).thenReturn(List.of(record));

        List<MsgUserRecordDto> result = service.getPersonalRecordList(query);

        assertEquals(1, result.size());
        assertEquals("N1", result.get(0).getNoticeNo());
    }

    @Test
    void getPersonalRecordPageShouldWrapPageHelperResult() {
        MsgUserRecordDto query = new MsgUserRecordDto();
        query.setCurrent(1L);
        query.setSize(10L);
        when(mapper.getPersonalRecordList4Page(query)).thenReturn(recordPage());

        PageData<MsgUserRecordDto> result = service.getPersonalRecordPage(query);

        assertEquals(1L, result.getTotal());
        assertEquals(1, result.getRecords().size());
        assertEquals("N1", result.getRecords().get(0).getNoticeNo());
    }

    @Test
    void getNoticeShouldReturnNullWhenNoticeNoBlank() {
        assertNull(service.getNotice(" "));
        assertNull(service.getNotice(null));
    }

    @Test
    void getNoticeShouldQueryAndUpdateShowTimes() {
        openIdentity();
        MsgUserRecordDto info = new MsgUserRecordDto();
        info.setId(5L);
        info.setNoticeNo("N1");
        when(mapper.getNoticeInfo(any(MsgUserRecordDto.class))).thenReturn(info);
        when(mapper.updateShowTimes(5L)).thenReturn(1);

        MsgUserRecordDto result = service.getNotice("N1");

        assertSame(info, result);
        ArgumentCaptor<MsgUserRecordDto> captor = ArgumentCaptor.forClass(MsgUserRecordDto.class);
        verify(mapper).getNoticeInfo(captor.capture());
        assertEquals("N1", captor.getValue().getNoticeNo());
        assertEquals("U001", captor.getValue().getUserCode());
        verify(mapper).updateShowTimes(5L);
    }

    @Test
    void getNoticeShouldThrowWhenRecordNotExist() {
        openIdentity();
        when(mapper.getNoticeInfo(any(MsgUserRecordDto.class))).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class, () -> service.getNotice("N404"));
        assertEquals("消息不存在！", ex.getMessage());
    }

    @Test
    void getNoticeByIdShouldReturnNullWhenIdNull() {
        assertNull(service.getNoticeById(null));
    }

    @Test
    void getNoticeByIdShouldQueryAndUpdateShowTimes() {
        openIdentity();
        MsgUserRecordDto info = new MsgUserRecordDto();
        info.setId(5L);
        when(mapper.getNoticeInfoById(any(MsgUserRecordDto.class))).thenReturn(info);
        when(mapper.updateShowTimes(5L)).thenReturn(1);

        MsgUserRecordDto result = service.getNoticeById(5L);

        assertSame(info, result);
        ArgumentCaptor<MsgUserRecordDto> captor = ArgumentCaptor.forClass(MsgUserRecordDto.class);
        verify(mapper).getNoticeInfoById(captor.capture());
        assertEquals(5L, captor.getValue().getId());
        assertEquals("U001", captor.getValue().getUserCode());
        verify(mapper).updateShowTimes(5L);
    }

    @Test
    void getNoticeByIdShouldThrowWhenRecordNotExist() {
        openIdentity();
        when(mapper.getNoticeInfoById(any(MsgUserRecordDto.class))).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class, () -> service.getNoticeById(404L));
        assertEquals("消息不存在！", ex.getMessage());
    }

    @Test
    void userMarkRecodeReadedShouldThrowWhenNoIds() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> service.userMarkRecodeReaded(new MsgUserRecord()));
        assertEquals("没有可以操作的数据！", ex.getMessage());
    }

    @Test
    void userMarkRecodeReadedShouldMergeIdAndIds() {
        openIdentity();
        MsgUserRecord entity = new MsgUserRecord();
        entity.setId(1L);
        entity.setIds(List.of(2L, 3L));
        when(mapper.markRecodeAsReaded(any(MsgUserRecord.class))).thenReturn(2);

        Integer result = service.userMarkRecodeReaded(entity);

        assertEquals(2, result);
        ArgumentCaptor<MsgUserRecord> captor = ArgumentCaptor.forClass(MsgUserRecord.class);
        verify(mapper).markRecodeAsReaded(captor.capture());
        assertEquals(List.of(1L, 2L, 3L), captor.getValue().getIds());
        assertEquals("U001", captor.getValue().getUserCode());
    }

    @Test
    void userMarkRecodeReadedShouldSupportIdsOnly() {
        openIdentity();
        MsgUserRecord entity = new MsgUserRecord();
        entity.setIds(List.of(2L));
        when(mapper.markRecodeAsReaded(any(MsgUserRecord.class))).thenReturn(1);

        Integer result = service.userMarkRecodeReaded(entity);

        assertEquals(1, result);
        ArgumentCaptor<MsgUserRecord> captor = ArgumentCaptor.forClass(MsgUserRecord.class);
        verify(mapper).markRecodeAsReaded(captor.capture());
        assertEquals(List.of(2L), captor.getValue().getIds());
    }

}
