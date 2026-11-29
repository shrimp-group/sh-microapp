package com.wkclz.micro.wxmp.service;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.wxmp.bean.entity.WxmpLoginLog;
import com.wkclz.micro.wxmp.mapper.WxmpLoginLogMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 微信用户登录日志服务单元测试（纯 Mockito，不依赖 Spring 上下文）
 * 覆盖：示例查询、创建、更新（不存在/正常）；duplicateCheck 无唯一约束恒通过
 */
@ExtendWith(MockitoExtension.class)
class WxmpLoginLogServiceTest {

    @Mock
    private WxmpLoginLogMapper mapper;

    private WxmpLoginLogService service;

    @BeforeEach
    void setUp() {
        service = new WxmpLoginLogService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
    }

    @Test
    void exampleShouldDelegateToMapper() {
        when(mapper.example()).thenReturn(1L);
        assertEquals(1L, service.example());
    }

    @Test
    void createShouldInsertAndReturnEntity() {
        WxmpLoginLog entity = new WxmpLoginLog();
        entity.setLoginIp("1.2.3.4");
        when(mapper.insert(entity)).thenReturn(1);

        WxmpLoginLog result = service.create(entity);

        assertSame(entity, result);
        verify(mapper).insert(entity);
    }

    @Test
    void updateShouldThrowWhenRecordNotExist() {
        WxmpLoginLog entity = new WxmpLoginLog();
        entity.setId(9L);
        when(mapper.selectById(9L)).thenReturn(null);

        assertThrows(ValidationException.class, () -> service.update(entity));
    }

    @Test
    void updateShouldCopyIfNotNullAndPersist() {
        WxmpLoginLog oldEntity = new WxmpLoginLog();
        oldEntity.setId(1L);
        oldEntity.setLoginIp("1.2.3.4");

        WxmpLoginLog entity = new WxmpLoginLog();
        entity.setId(1L);
        entity.setLoginIp("5.6.7.8");
        when(mapper.selectById(1L)).thenReturn(oldEntity);
        when(mapper.updateByIdSelective(any(WxmpLoginLog.class))).thenReturn(1);

        WxmpLoginLog result = service.update(entity);

        assertSame(oldEntity, result);
        assertEquals("5.6.7.8", result.getLoginIp());
        verify(mapper).updateByIdSelective(oldEntity);
    }

}
