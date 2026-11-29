package com.wkclz.micro.msg.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.msg.bean.dto.MsgNotificationDto;
import com.wkclz.micro.msg.bean.entity.MsgNotification;
import com.wkclz.micro.msg.bean.entity.MsgUserRecord;
import com.wkclz.micro.msg.mapper.MsgNotificationMapper;
import com.wkclz.micro.msg.mapper.MsgUserRecordMapper;
import com.wkclz.redis.helper.RedisIdGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 消息通知服务单元测试（纯 Mockito，不依赖 Spring 上下文）
 * 覆盖：通知分页、创建并发布（去重生成用户记录）、修改（记录不存在/正常）
 */
@ExtendWith(MockitoExtension.class)
class MsgNotificationServiceTest {

    @Mock
    private MsgNotificationMapper mapper;
    @Mock
    private MsgUserRecordMapper msgUserRecordMapper;
    @Mock
    private RedisIdGenerator redisIdGenerator;

    private MsgNotificationService service;

    @BeforeEach
    void setUp() {
        service = new MsgNotificationService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        ReflectionTestUtils.setField(service, "msgUserRecordMapper", msgUserRecordMapper);
        ReflectionTestUtils.setField(service, "redisIdGenerator", redisIdGenerator);
    }

    private Page<MsgNotificationDto> notificationPage() {
        MsgNotificationDto dto = new MsgNotificationDto();
        dto.setNoticeNo("N1");
        dto.setTitle("title");
        Page<MsgNotificationDto> page = new Page<>(1, 10);
        page.addAll(List.of(dto));
        page.setTotal(1);
        return page;
    }

    @Test
    void getNotificationPageShouldWrapPageHelperResult() {
        MsgNotificationDto query = new MsgNotificationDto();
        query.setCurrent(1L);
        query.setSize(10L);
        when(mapper.getNotificationList(query)).thenReturn(notificationPage());

        PageData<MsgNotificationDto> result = service.getNotificationPage(query);

        assertEquals(1L, result.getTotal());
        assertEquals(1, result.getRecords().size());
        assertEquals("N1", result.getRecords().get(0).getNoticeNo());
    }

    @Test
    void createNotificationShouldDeduplicateUsersAndInsertRecords() {
        MsgNotificationDto dto = new MsgNotificationDto();
        dto.setUserCode("ADMIN");
        dto.setTitle("title");
        dto.setContent("content");
        dto.setExtUrl("https://example.com");
        dto.setSentToUser("U1");
        dto.setSentToUsers(List.of("U1", "U2", "U2"));
        when(redisIdGenerator.generateIdWithPrefix("msg_")).thenReturn("msg_001");
        when(mapper.insert(any(MsgNotification.class))).thenReturn(1);
        when(msgUserRecordMapper.insertBatch(anyList())).thenReturn(2);

        Integer result = service.createNotification(dto);

        assertEquals(1, result);
        ArgumentCaptor<MsgNotification> noticeCaptor = ArgumentCaptor.forClass(MsgNotification.class);
        verify(mapper).insert(noticeCaptor.capture());
        assertEquals("msg_001", noticeCaptor.getValue().getNoticeNo());
        assertEquals("ADMIN", noticeCaptor.getValue().getUserCode());
        assertEquals("title", noticeCaptor.getValue().getTitle());
        assertEquals("content", noticeCaptor.getValue().getContent());
        assertEquals("https://example.com", noticeCaptor.getValue().getExtUrl());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<MsgUserRecord>> recordsCaptor = ArgumentCaptor.forClass(List.class);
        verify(msgUserRecordMapper).insertBatch(recordsCaptor.capture());
        List<MsgUserRecord> records = recordsCaptor.getValue();
        assertEquals(2, records.size());
        assertEquals("U1", records.get(0).getUserCode());
        assertEquals("U2", records.get(1).getUserCode());
        assertEquals("msg_001", records.get(0).getNoticeNo());
        assertEquals(0, records.get(0).getReadStatus());
        assertEquals(0, records.get(0).getShowTimes());
    }

    @Test
    void createNotificationShouldSupportEmptyTargets() {
        MsgNotificationDto dto = new MsgNotificationDto();
        dto.setTitle("title");
        dto.setContent("content");
        when(redisIdGenerator.generateIdWithPrefix("msg_")).thenReturn("msg_002");
        when(mapper.insert(any(MsgNotification.class))).thenReturn(1);
        when(msgUserRecordMapper.insertBatch(anyList())).thenReturn(0);

        Integer result = service.createNotification(dto);

        assertEquals(1, result);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<MsgUserRecord>> recordsCaptor = ArgumentCaptor.forClass(List.class);
        verify(msgUserRecordMapper).insertBatch(recordsCaptor.capture());
        assertEquals(0, recordsCaptor.getValue().size());
    }

    @Test
    void updateShouldThrowWhenRecordNotExist() {
        MsgNotification entity = new MsgNotification();
        entity.setId(9L);
        when(mapper.selectById(9L)).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class, () -> service.update(entity));
        assertNotNull(ex.getMessage());
    }

    @Test
    void updateShouldCopyIfNotNullAndSelectiveUpdate() {
        MsgNotification old = new MsgNotification();
        old.setId(1L);
        old.setNoticeNo("N1");
        old.setTitle("old");
        when(mapper.selectById(1L)).thenReturn(old);
        when(mapper.updateByIdSelective(any(MsgNotification.class))).thenReturn(1);

        MsgNotification entity = new MsgNotification();
        entity.setId(1L);
        entity.setTitle("new");
        entity.setContent("new-content");

        MsgNotification result = service.update(entity);

        assertEquals("N1", result.getNoticeNo());
        assertEquals("new", result.getTitle());
        assertEquals("new-content", result.getContent());
        verify(mapper).updateByIdSelective(old);
    }

}
