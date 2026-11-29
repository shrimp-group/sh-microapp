package com.wkclz.micro.msg.service;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.msg.bean.entity.MsgTemplate;
import com.wkclz.micro.msg.mapper.MsgTemplateMapper;
import com.wkclz.redis.helper.RedisIdGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 消息模板服务单元测试（纯 Mockito，不依赖 Spring 上下文）
 * 覆盖：示例查询、创建（编码生成/自带编码）、修改（不存在/正常）、保存分流、删除（不存在/正常）
 */
@ExtendWith(MockitoExtension.class)
class MsgTemplateServiceTest {

    @Mock
    private MsgTemplateMapper mapper;
    @Mock
    private RedisIdGenerator redisIdGenerator;

    private MsgTemplateService service;

    @BeforeEach
    void setUp() {
        service = new MsgTemplateService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        ReflectionTestUtils.setField(service, "redisIdGenerator", redisIdGenerator);
    }

    private MsgTemplate oldTemplate() {
        MsgTemplate old = new MsgTemplate();
        old.setId(1L);
        old.setTemplateCode("T1");
        old.setTemplateName("old-name");
        old.setTitle("old-title");
        return old;
    }

    @Test
    void exampleShouldDelegateToMapper() {
        when(mapper.example()).thenReturn(1L);
        assertEquals(1L, service.example());
    }

    @Test
    void createShouldGenerateTemplateCodeWhenBlank() {
        MsgTemplate entity = new MsgTemplate();
        entity.setTemplateName("name");
        when(redisIdGenerator.generateIdWithPrefix("msg_")).thenReturn("msg_001");
        when(mapper.insert(any(MsgTemplate.class))).thenReturn(1);

        MsgTemplate result = service.create(entity);

        assertEquals("msg_001", result.getTemplateCode());
        verify(mapper).insert(entity);
    }

    @Test
    void createShouldKeepTemplateCodeWhenPresent() {
        MsgTemplate entity = new MsgTemplate();
        entity.setTemplateCode("T-CODE");
        entity.setTemplateName("name");
        when(mapper.insert(any(MsgTemplate.class))).thenReturn(1);

        MsgTemplate result = service.create(entity);

        assertEquals("T-CODE", result.getTemplateCode());
        verify(redisIdGenerator, never()).generateIdWithPrefix(any());
        verify(mapper).insert(entity);
    }

    @Test
    void updateShouldThrowWhenRecordNotExist() {
        MsgTemplate entity = new MsgTemplate();
        entity.setId(9L);
        when(mapper.selectById(9L)).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class, () -> service.update(entity));
        assertNotNull(ex.getMessage());
    }

    @Test
    void updateShouldKeepTemplateCodeAndCopyIfNotNull() {
        MsgTemplate old = oldTemplate();
        when(mapper.selectById(1L)).thenReturn(old);
        when(mapper.updateByIdSelective(any(MsgTemplate.class))).thenReturn(1);

        MsgTemplate entity = new MsgTemplate();
        entity.setId(1L);
        entity.setTemplateCode("T-NEW");
        entity.setTemplateName("new-name");

        MsgTemplate result = service.update(entity);

        assertEquals("T1", result.getTemplateCode());
        assertEquals("new-name", result.getTemplateName());
        verify(mapper).updateByIdSelective(old);
    }

    @Test
    void saveShouldRouteToCreateWhenIdNull() {
        MsgTemplate entity = new MsgTemplate();
        entity.setTemplateName("name");
        when(mapper.insert(any(MsgTemplate.class))).thenReturn(1);

        MsgTemplate result = service.save(entity);

        assertSame(entity, result);
        verify(mapper).insert(entity);
        verify(mapper, never()).updateByIdSelective(any());
    }

    @Test
    void saveShouldRouteToUpdateWhenIdPresent() {
        MsgTemplate old = oldTemplate();
        when(mapper.selectById(1L)).thenReturn(old);
        when(mapper.updateByIdSelective(any(MsgTemplate.class))).thenReturn(1);

        MsgTemplate entity = new MsgTemplate();
        entity.setId(1L);
        entity.setTemplateName("new-name");

        MsgTemplate result = service.save(entity);

        assertEquals("new-name", result.getTemplateName());
        verify(mapper).updateByIdSelective(old);
        verify(mapper, never()).insert(any());
    }

    @Test
    void removeShouldThrowWhenRecordNotExist() {
        MsgTemplate entity = new MsgTemplate();
        entity.setId(9L);
        when(mapper.selectById(9L)).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class, () -> service.remove(entity));
        assertNotNull(ex.getMessage());
    }

    @Test
    void removeShouldDeleteByIdEntityWhenExist() {
        MsgTemplate old = oldTemplate();
        when(mapper.selectById(1L)).thenReturn(old);
        when(mapper.deleteByIdEntity(any(MsgTemplate.class))).thenReturn(1);

        MsgTemplate entity = new MsgTemplate();
        entity.setId(1L);

        MsgTemplate result = service.remove(entity);

        assertSame(old, result);
        ArgumentCaptor<MsgTemplate> captor = ArgumentCaptor.forClass(MsgTemplate.class);
        verify(mapper).deleteByIdEntity(captor.capture());
        assertEquals(1L, captor.getValue().getId());
        assertEquals("old-name", captor.getValue().getTemplateName());
    }

}
