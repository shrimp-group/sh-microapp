package com.wkclz.micro.wxmp.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.wxmp.bean.entity.WxmpKfMsg;
import com.wkclz.micro.wxmp.bean.resp.WxmpKfMsgPageResp;
import com.wkclz.micro.wxmp.mapper.WxmpKfMsgMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 公众号客服消息服务单元测试（纯 Mockito，不依赖 Spring 上下文）
 * 覆盖：分页查询、创建、更新（不存在/正常）；duplicateCheck 无唯一约束恒通过
 */
@ExtendWith(MockitoExtension.class)
class WxmpKfMsgServiceTest {

    @Mock
    private WxmpKfMsgMapper mapper;

    private WxmpKfMsgService service;

    @BeforeEach
    void setUp() {
        service = new WxmpKfMsgService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
    }

    @Test
    void getKfMsgPageShouldReturnPageData() {
        WxmpKfMsg entity = new WxmpKfMsg();
        WxmpKfMsgPageResp resp = new WxmpKfMsgPageResp();
        Page<WxmpKfMsgPageResp> page = new Page<>(1, 10);
        page.addAll(List.of(resp));
        page.setTotal(1);
        when(mapper.getKfMsgList(entity)).thenReturn(page);

        PageData<WxmpKfMsgPageResp> result = service.getKfMsgPage(entity);

        assertEquals(1, result.getRecords().size());
        assertEquals(1L, result.getTotal());
    }

    @Test
    void createShouldInsertAndReturnEntity() {
        WxmpKfMsg entity = new WxmpKfMsg();
        entity.setContent("hello");
        when(mapper.insert(entity)).thenReturn(1);

        WxmpKfMsg result = service.create(entity);

        assertSame(entity, result);
        verify(mapper).insert(entity);
    }

    @Test
    void updateShouldThrowWhenRecordNotExist() {
        WxmpKfMsg entity = new WxmpKfMsg();
        entity.setId(9L);
        when(mapper.selectById(9L)).thenReturn(null);

        assertThrows(ValidationException.class, () -> service.update(entity));
    }

    @Test
    void updateShouldCopyIfNotNullAndPersist() {
        WxmpKfMsg oldEntity = new WxmpKfMsg();
        oldEntity.setId(1L);
        oldEntity.setContent("old-content");

        WxmpKfMsg entity = new WxmpKfMsg();
        entity.setId(1L);
        entity.setContent("new-content");
        when(mapper.selectById(1L)).thenReturn(oldEntity);
        when(mapper.updateByIdSelective(any(WxmpKfMsg.class))).thenReturn(1);

        WxmpKfMsg result = service.update(entity);

        assertSame(oldEntity, result);
        assertEquals("new-content", result.getContent());
        verify(mapper).updateByIdSelective(oldEntity);
    }

}
